package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TargetCountry(
    val code: String,
    val displayName: String,
    val flagEmoji: String,
    val edgeRegion: String,
    val timezoneLabel: String,
    val probeUrl: String
) {
    USA(
        code = "US",
        displayName = "USA",
        flagEmoji = "\uD83C\uDDFA\uD83C\uDDF8",
        edgeRegion = "US-East (Virginia)",
        timezoneLabel = "EST / PST",
        probeUrl = "https://www.usa.gov"
    ),
    UK(
        code = "UK",
        displayName = "UK",
        flagEmoji = "\uD83C\uDDEC\uD83C\uDDE7",
        edgeRegion = "EU-West (London)",
        timezoneLabel = "GMT / BST",
        probeUrl = "https://www.gov.uk"
    ),
    GERMANY(
        code = "DE",
        displayName = "Germany",
        flagEmoji = "\uD83C\uDDE9\uD83C\uDDEA",
        edgeRegion = "EU-Central (Frankfurt)",
        timezoneLabel = "CET / CEST",
        probeUrl = "https://www.bundesregierung.de"
    ),
    CANADA(
        code = "CA",
        displayName = "Canada",
        flagEmoji = "\uD83C\uDDE8\uD83C\uDDE6",
        edgeRegion = "CA-Central (Montreal)",
        timezoneLabel = "EST / MST",
        probeUrl = "https://www.canada.ca"
    ),
    AUSTRALIA(
        code = "AU",
        displayName = "Australia",
        flagEmoji = "\uD83C\uDDE6\uD83C\uDDFA",
        edgeRegion = "AP-Southeast (Sydney)",
        timezoneLabel = "AEST / AEDT",
        probeUrl = "https://www.abc.net.au"
    );

    companion object {
        fun fromDisplayName(name: String): TargetCountry =
            entries.firstOrNull {
                it.displayName.equals(name, ignoreCase = true) ||
                    it.name.equals(name, ignoreCase = true) ||
                    it.code.equals(name, ignoreCase = true)
            } ?: USA
    }
}

enum class CampaignStatus {
    READY,
    ACTIVE,
    PAUSED,
    ARCHIVED;

    companion object {
        fun safeValueOf(raw: String): CampaignStatus =
            entries.firstOrNull { it.name == raw } ?: READY
    }
}

enum class AnalyticsSource(val label: String) {
    NONE("Not Connected"),
    CREATOR_VERIFIED("Creator Verified Insights"),
    META_GRAPH_API("Meta Graph API");

    companion object {
        fun safeValueOf(raw: String): AnalyticsSource =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val creatorHandle: String = "",
    val preferredCountries: List<String> = listOf("USA", "UK", "Germany", "Canada", "Australia"),
    val analyticsAuthorized: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReelCampaign(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reelUrl: String = "",
    val reelShortcode: String = "",
    val title: String = "",
    val nicheTopic: String = "",
    val targetCountries: List<String> = listOf("USA"),
    val status: String = CampaignStatus.READY.name,
    val cdnEdgeRegion: String = "US-East (Virginia)",
    val cdnLatencyMs: Long = 0L,
    val cdnVerified: Boolean = false,
    val aiHashtags: List<String> = emptyList(),
    val aiCommunities: List<String> = emptyList(),
    val aiRecommendations: String = "",
    val aiPeakWindow: String = "",
    val analyticsSource: String = AnalyticsSource.NONE.name,
    val totalVerifiedViews: Long = 0L,
    val viewsUsa: Long = 0L,
    val viewsUk: Long = 0L,
    val viewsGermany: Long = 0L,
    val viewsCanada: Long = 0L,
    val viewsAustralia: Long = 0L,
    val topAgeGroup: String = "",
    val audienceFemalePct: Long = 0L,
    val audienceMalePct: Long = 0L,
    val savesCount: Long = 0L,
    val sharesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedStatus(): CampaignStatus = CampaignStatus.safeValueOf(status)
    fun parsedAnalyticsSource(): AnalyticsSource = AnalyticsSource.safeValueOf(analyticsSource)
    fun hasAuthorizedAnalytics(): Boolean = parsedAnalyticsSource() != AnalyticsSource.NONE
}

data class ReelUrlValidationResult(
    val valid: Boolean,
    val sanitizedUrl: String,
    val shortcode: String,
    val errorMessage: String? = null
)

data class EdgeNodeTelemetry(
    val country: TargetCountry,
    val latencyMs: Long,
    val reachable: Boolean,
    val protocol: String,
    val statusCode: Int,
    val note: String
)

data class GlobalEdgeBenchmarkReport(
    val activeEdgePop: String,
    val tlsVersion: String,
    val nodes: List<EdgeNodeTelemetry>,
    val fastestRegion: String,
    val fastestLatencyMs: Long,
    val urlVerified: Boolean,
    val urlStatusMessage: String
)

data class CountryContentTip(
    val country: String,
    val localizationTip: String,
    val hashtags: List<String>,
    val communities: List<String>,
    val peakWindow: String
)

data class AudienceDiscoveryBlueprint(
    val organicSummary: String,
    val allHashtags: List<String>,
    val allCommunities: List<String>,
    val combinedPeakWindow: String,
    val countryTips: List<CountryContentTip>
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
