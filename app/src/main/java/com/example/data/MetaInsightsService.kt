package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class MetaGraphInsightsResult(
    val totalViews: Long,
    val savesCount: Long,
    val sharesCount: Long
)

class MetaInsightsService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    /**
     * Queries the official Meta Instagram Graph API v21.0 using a creator-provided
     * Instagram Professional OAuth access token and IG Media ID.
     * Never asks for or accepts Instagram passwords.
     */
    suspend fun fetchAuthorizedMediaInsights(
        igMediaId: String,
        accessToken: String
    ): Result<MetaGraphInsightsResult> = withContext(Dispatchers.IO) {
        val cleanMediaId = igMediaId.trim()
        val cleanToken = accessToken.trim()
        if (cleanMediaId.isEmpty() || cleanToken.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Both IG Media ID and authorized Meta Graph API token are required.")
            )
        }

        try {
            val url = "https://graph.facebook.com/v21.0/$cleanMediaId/insights"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("metric", "plays,saved,shares")
                .addQueryParameter("access_token", cleanToken)
                .build()

            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errorMsg = try {
                        JSONObject(body).optJSONObject("error")?.optString("message")
                    } catch (_: Exception) {
                        null
                    }
                    return@withContext Result.failure(
                        IllegalStateException(
                            errorMsg ?: "Meta Graph API returned HTTP ${resp.code}. Verify token permissions (instagram_manage_insights)."
                        )
                    )
                }

                val root = JSONObject(body)
                val dataArr = root.optJSONArray("data")
                var plays = 0L
                var saved = 0L
                var shares = 0L

                if (dataArr != null) {
                    for (i in 0 until dataArr.length()) {
                        val metricObj = dataArr.getJSONObject(i)
                        val name = metricObj.optString("name")
                        val valuesArr = metricObj.optJSONArray("values")
                        val value = if (valuesArr != null && valuesArr.length() > 0) {
                            valuesArr.getJSONObject(0).optLong("value", 0L)
                        } else {
                            0L
                        }
                        when (name) {
                            "plays", "views" -> plays = value
                            "saved" -> saved = value
                            "shares" -> shares = value
                        }
                    }
                }

                Result.success(
                    MetaGraphInsightsResult(
                        totalViews = plays,
                        savesCount = saved,
                        sharesCount = shares
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
