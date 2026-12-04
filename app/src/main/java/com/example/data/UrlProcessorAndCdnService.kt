package com.example.data

import com.example.model.EdgeNodeTelemetry
import com.example.model.GlobalEdgeBenchmarkReport
import com.example.model.ReelUrlValidationResult
import com.example.model.TargetCountry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.util.concurrent.TimeUnit

class UrlProcessorAndCdnService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(7, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun validateAndSanitizeReelUrl(rawUrl: String): ReelUrlValidationResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return ReelUrlValidationResult(
                valid = false,
                sanitizedUrl = "",
                shortcode = "",
                errorMessage = "Enter a public Instagram Reel URL."
            )
        }

        val withScheme = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.removePrefix("http://")
            else -> "https://$trimmed"
        }

        return try {
            val uri = URI(withScheme)
            val host = uri.host?.lowercase().orEmpty()
            if (!host.endsWith("instagram.com")) {
                return ReelUrlValidationResult(
                    valid = false,
                    sanitizedUrl = "",
                    shortcode = "",
                    errorMessage = "URL must be a valid instagram.com link."
                )
            }

            val segments = uri.path.orEmpty().split("/").filter { it.isNotBlank() }
            val reelIndex = segments.indexOfFirst {
                it.equals("reel", ignoreCase = true) ||
                    it.equals("reels", ignoreCase = true) ||
                    it.equals("p", ignoreCase = true)
            }

            if (reelIndex == -1 || reelIndex + 1 >= segments.size) {
                return ReelUrlValidationResult(
                    valid = false,
                    sanitizedUrl = "",
                    shortcode = "",
                    errorMessage = "Link must contain /reel/<shortcode> or /p/<shortcode>."
                )
            }

            val shortcode = segments[reelIndex + 1].take(64)
            if (!shortcode.matches(Regex("^[A-Za-z0-9_\\-]+$"))) {
                return ReelUrlValidationResult(
                    valid = false,
                    sanitizedUrl = "",
                    shortcode = "",
                    errorMessage = "Invalid Reel shortcode characters."
                )
            }

            val cleanUrl = "https://www.instagram.com/reel/$shortcode/"
            ReelUrlValidationResult(
                valid = true,
                sanitizedUrl = cleanUrl,
                shortcode = shortcode
            )
        } catch (e: Exception) {
            ReelUrlValidationResult(
                valid = false,
                sanitizedUrl = "",
                shortcode = "",
                errorMessage = "Malformed URL: ${e.localizedMessage ?: "unable to parse"}"
            )
        }
    }

    suspend fun runGlobalEdgeBenchmark(
        targetReelUrl: String?,
        countries: List<TargetCountry> = TargetCountry.entries
    ): GlobalEdgeBenchmarkReport = withContext(Dispatchers.IO) {
        coroutineScope {
            val traceJob = async { fetchCloudflareEdgeTrace() }
            val nodeJobs = countries.map { country ->
                async { probeRegionalEndpoint(country) }
            }
            val urlJob = async {
                if (!targetReelUrl.isNullOrBlank()) verifyHttpsUrlReachable(targetReelUrl)
                else Pair(false, "No Reel URL provided for TLS inspection.")
            }

            val (edgePop, tlsVersion) = traceJob.await()
            val nodeResults = nodeJobs.awaitAll()
            val (urlReachable, urlMsg) = urlJob.await()

            val reachableNodes = nodeResults.filter { it.reachable }
            val fastest = reachableNodes.minByOrNull { it.latencyMs }

            GlobalEdgeBenchmarkReport(
                activeEdgePop = edgePop,
                tlsVersion = tlsVersion,
                nodes = nodeResults,
                fastestRegion = fastest?.country?.edgeRegion ?: "No reachable node",
                fastestLatencyMs = fastest?.latencyMs ?: 0L,
                urlVerified = urlReachable,
                urlStatusMessage = urlMsg
            )
        }
    }

    private fun fetchCloudflareEdgeTrace(): Pair<String, String> {
        return try {
            val req = Request.Builder()
                .url("https://www.cloudflare.com/cdn-cgi/trace")
                .header("User-Agent", "Tier1Reach-Android/1.0")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val map = body.lines().mapNotNull { line ->
                    val idx = line.indexOf('=')
                    if (idx > 0) line.substring(0, idx) to line.substring(idx + 1) else null
                }.toMap()
                val colo = map["colo"] ?: "Global Anycast"
                val loc = map["loc"] ?: "--"
                val tls = map["tls"] ?: "TLSv1.3"
                Pair("$colo ($loc)", tls)
            }
        } catch (_: Exception) {
            Pair("Unavailable (Offline)", "TLS check skipped")
        }
    }

    private fun probeRegionalEndpoint(country: TargetCountry): EdgeNodeTelemetry {
        val startNs = System.nanoTime()
        return try {
            val req = Request.Builder()
                .url(country.probeUrl)
                .header("User-Agent", "Tier1Reach-Android/1.0")
                .head()
                .build()
            client.newCall(req).execute().use { resp ->
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                val proto = resp.protocol.toString().uppercase()
                EdgeNodeTelemetry(
                    country = country,
                    latencyMs = elapsedMs,
                    reachable = resp.code in 200..499,
                    protocol = proto,
                    statusCode = resp.code,
                    note = if (resp.isSuccessful || resp.code in 300..399) {
                        "HTTPS edge route active (${elapsedMs}ms)"
                    } else {
                        "HTTP ${resp.code} (${elapsedMs}ms)"
                    }
                )
            }
        } catch (e: Exception) {
            EdgeNodeTelemetry(
                country = country,
                latencyMs = 0L,
                reachable = false,
                protocol = "--",
                statusCode = 0,
                note = "Probe unreachable: ${e.javaClass.simpleName}"
            )
        }
    }

    private fun verifyHttpsUrlReachable(sanitizedUrl: String): Pair<Boolean, String> {
        if (!sanitizedUrl.startsWith("https://")) {
            return Pair(false, "Insecure scheme rejected. HTTPS required.")
        }
        return try {
            val req = Request.Builder()
                .url(sanitizedUrl)
                .header("User-Agent", "Tier1Reach-Android/1.0")
                .head()
                .build()
            client.newCall(req).execute().use { resp ->
                Pair(
                    true,
                    "HTTPS TLS handshake verified (HTTP ${resp.code}). Tracking params stripped."
                )
            }
        } catch (e: Exception) {
            Pair(
                false,
                "Sanitized to HTTPS locally; remote check unreachable (${e.javaClass.simpleName})."
            )
        }
    }
}
