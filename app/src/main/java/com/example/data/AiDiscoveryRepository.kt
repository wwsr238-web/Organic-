package com.example.data

import android.util.Log
import com.example.model.AudienceDiscoveryBlueprint
import com.example.model.CountryContentTip
import com.example.model.TargetCountry
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiDiscoveryRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiDiscoveryRepository {

    private val discoverySchema = Schema.obj(
        properties = mapOf(
            "organicSummary" to Schema.string(
                description = "2-3 sentence summary of how to position this Reel organically for genuine Tier-1 audiences without bots or fake engagement."
            ),
            "combinedPeakWindow" to Schema.string(
                description = "Recommended posting window across selected target timezones (e.g., 17:30-19:30 EST / 18:30-20:30 GMT)."
            ),
            "countryTips" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "country" to Schema.string(description = "Country name (USA, UK, Germany, Canada, or Australia)"),
                        "localizationTip" to Schema.string(description = "Specific hook, caption, cultural nuance, or subtitle tip for audiences in this country."),
                        "hashtags" to Schema.array(
                            items = Schema.string(),
                            description = "4 to 5 relevant, non-spammy organic Instagram hashtags for this country and niche."
                        ),
                        "communities" to Schema.array(
                            items = Schema.string(),
                            description = "2 to 3 real creator subcultures or niche community hubs in this country."
                        ),
                        "peakWindow" to Schema.string(description = "Local peak posting time in that country's timezone.")
                    )
                ),
                description = "Per-country discovery and localization recommendations."
            )
        )
    )

    private val systemPrompt = content {
        text(
            "You are an ethical, Meta-policy-compliant Instagram Reels organic audience strategist for Tier1 Reach. " +
                "Help creators reach genuine human audiences in Tier-1 countries (USA, UK, Germany, Canada, Australia) " +
                "through cultural localization, relevant niche communities, clean searchable hashtags, and optimal posting windows. " +
                "STRICT RULES: Never recommend bots, view pods, engagement exchanges, automated playback, or paid ad buying. " +
                "Never promise or guarantee view counts or viral reach."
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = discoverySchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateDiscoveryBlueprint(
        reelTitle: String,
        nicheTopic: String,
        targetCountries: List<TargetCountry>,
        reelShortcode: String
    ): Result<AudienceDiscoveryBlueprint> {
        return try {
            val countriesText = targetCountries.joinToString(", ") { "${it.displayName} (${it.timezoneLabel})" }
            val prompt = """
                Analyze this Instagram Reel campaign for legitimate organic audience discovery:
                - Reel Title: $reelTitle
                - Content Niche / Topic: $nicheTopic
                - Reel Shortcode: $reelShortcode
                - Target Tier-1 Countries: $countriesText

                Provide tailored country-specific content localization tips (caption phrasing, cultural hooks, language/subtitle notes such as UK vs US spelling or German dual-captions), authentic niche communities, 4-5 clean niche hashtags per country (always starting with #), and local peak posting windows.
            """.trimIndent()

            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("AI model returned an empty response."))
            }

            val root = JSONObject(jsonString)
            val organicSummary = root.optString("organicSummary", "")
            val combinedPeakWindow = root.optString("combinedPeakWindow", "")
            val tipsJsonArray = root.optJSONArray("countryTips")

            val countryTips = mutableListOf<CountryContentTip>()
            val mergedHashtags = linkedSetOf<String>()
            val mergedCommunities = linkedSetOf<String>()

            if (tipsJsonArray != null) {
                for (i in 0 until tipsJsonArray.length()) {
                    val obj = tipsJsonArray.getJSONObject(i)
                    val countryName = obj.optString("country")
                    val tipText = obj.optString("localizationTip")
                    val peak = obj.optString("peakWindow")

                    val tagsArray = obj.optJSONArray("hashtags")
                    val tags = if (tagsArray != null) {
                        (0 until tagsArray.length()).mapNotNull { idx ->
                            val raw = tagsArray.optString(idx).trim()
                            if (raw.isEmpty()) null else if (raw.startsWith("#")) raw else "#$raw"
                        }
                    } else emptyList()

                    val commArray = obj.optJSONArray("communities")
                    val comms = if (commArray != null) {
                        (0 until commArray.length()).mapNotNull { idx ->
                            commArray.optString(idx).trim().takeIf { it.isNotEmpty() }
                        }
                    } else emptyList()

                    mergedHashtags.addAll(tags)
                    mergedCommunities.addAll(comms)
                    countryTips.add(
                        CountryContentTip(
                            country = countryName,
                            localizationTip = tipText,
                            hashtags = tags,
                            communities = comms,
                            peakWindow = peak
                        )
                    )
                }
            }

            Result.success(
                AudienceDiscoveryBlueprint(
                    organicSummary = organicSummary,
                    allHashtags = mergedHashtags.take(25),
                    allCommunities = mergedCommunities.take(15),
                    combinedPeakWindow = combinedPeakWindow,
                    countryTips = countryTips
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI discovery timed out after fallback attempt", e)
            Result.failure(IllegalStateException("Audience discovery timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate audience discovery blueprint", e)
            Result.failure(e)
        }
    }
}
