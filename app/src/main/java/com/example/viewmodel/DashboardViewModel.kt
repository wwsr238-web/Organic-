package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiDiscoveryRepository
import com.example.data.CampaignRepository
import com.example.data.MetaInsightsService
import com.example.data.UrlProcessorAndCdnService
import com.example.model.AnalyticsSource
import com.example.model.AudienceDiscoveryBlueprint
import com.example.model.CampaignStatus
import com.example.model.GlobalEdgeBenchmarkReport
import com.example.model.ReelCampaign
import com.example.model.ReelUrlValidationResult
import com.example.model.TargetCountry
import com.example.model.UiState
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface EdgeBenchmarkUiState {
    data object Idle : EdgeBenchmarkUiState
    data object Running : EdgeBenchmarkUiState
    data class Ready(val report: GlobalEdgeBenchmarkReport) : EdgeBenchmarkUiState
    data class Error(val message: String) : EdgeBenchmarkUiState
}

sealed interface DiscoveryUiState {
    data object Idle : DiscoveryUiState
    data object Loading : DiscoveryUiState
    data class Success(val blueprint: AudienceDiscoveryBlueprint) : DiscoveryUiState
    data class Error(val message: String) : DiscoveryUiState
}

class DashboardViewModel(
    private val repository: CampaignRepository,
    private val aiRepository: AiDiscoveryRepository,
    private val cdnService: UrlProcessorAndCdnService,
    private val metaInsightsService: MetaInsightsService,
    private val currentUserId: String,
    private val userDisplayName: String,
    private val userEmail: String
) : ViewModel() {

    val campaignsState: StateFlow<UiState<List<ReelCampaign>>> =
        repository.observeCampaigns(currentUserId)
            .map<List<ReelCampaign>, UiState<List<ReelCampaign>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing campaigns", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load campaigns"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing profile", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _edgeBenchmarkState = MutableStateFlow<EdgeBenchmarkUiState>(EdgeBenchmarkUiState.Idle)
    val edgeBenchmarkState: StateFlow<EdgeBenchmarkUiState> = _edgeBenchmarkState.asStateFlow()

    private val _discoveryState = MutableStateFlow<DiscoveryUiState>(DiscoveryUiState.Idle)
    val discoveryState: StateFlow<DiscoveryUiState> = _discoveryState.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, userDisplayName, userEmail)
                .onFailure { err ->
                    Log.w(TAG, "Could not initialize user profile: ${err.message}")
                }
        }
    }

    fun validateReelUrl(rawUrl: String): ReelUrlValidationResult =
        cdnService.validateAndSanitizeReelUrl(rawUrl)

    fun submitReelCampaign(
        rawUrl: String,
        title: String,
        nicheTopic: String,
        selectedCountries: List<TargetCountry>,
        onCreated: (String) -> Unit = {}
    ) {
        val urlCheck = cdnService.validateAndSanitizeReelUrl(rawUrl)
        if (!urlCheck.valid) {
            _actionMessage.value = urlCheck.errorMessage ?: "Invalid Instagram Reel URL."
            return
        }
        val cleanTitle = title.trim()
        val cleanNiche = nicheTopic.trim()
        if (cleanTitle.length < 2) {
            _actionMessage.value = "Campaign title must be at least 2 characters."
            return
        }
        if (cleanNiche.length < 2) {
            _actionMessage.value = "Enter a niche or content topic for audience discovery."
            return
        }
        if (selectedCountries.isEmpty()) {
            _actionMessage.value = "Select at least one Tier-1 target country."
            return
        }

        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val report = cdnService.runGlobalEdgeBenchmark(
                    targetReelUrl = urlCheck.sanitizedUrl,
                    countries = selectedCountries
                )
                _edgeBenchmarkState.value = EdgeBenchmarkUiState.Ready(report)

                val result = repository.createCampaign(
                    userId = currentUserId,
                    reelUrl = urlCheck.sanitizedUrl,
                    reelShortcode = urlCheck.shortcode,
                    title = cleanTitle,
                    nicheTopic = cleanNiche,
                    targetCountries = selectedCountries.map { it.displayName },
                    cdnEdgeRegion = report.fastestRegion,
                    cdnLatencyMs = report.fastestLatencyMs,
                    cdnVerified = report.urlVerified
                )

                result.onSuccess { newId ->
                    _actionMessage.value = "Campaign saved & edge route verified (${report.fastestRegion})."
                    onCreated(newId)
                }.onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Failed to save campaign."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _actionMessage.value = e.localizedMessage ?: "Submission failed."
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun runGlobalEdgeBenchmark(
        reelUrl: String?,
        countries: List<TargetCountry> = TargetCountry.entries,
        attachToCampaignId: String? = null
    ) {
        viewModelScope.launch {
            _edgeBenchmarkState.value = EdgeBenchmarkUiState.Running
            try {
                val sanitized = reelUrl?.takeIf { it.isNotBlank() }?.let {
                    val res = cdnService.validateAndSanitizeReelUrl(it)
                    if (res.valid) res.sanitizedUrl else it
                }
                val report = cdnService.runGlobalEdgeBenchmark(sanitized, countries)
                _edgeBenchmarkState.value = EdgeBenchmarkUiState.Ready(report)

                if (!attachToCampaignId.isNullOrBlank()) {
                    repository.updateCdnTelemetry(
                        userId = currentUserId,
                        campaignId = attachToCampaignId,
                        cdnEdgeRegion = report.fastestRegion,
                        cdnLatencyMs = report.fastestLatencyMs,
                        cdnVerified = report.urlVerified
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _edgeBenchmarkState.value = EdgeBenchmarkUiState.Error(
                    e.localizedMessage ?: "Edge benchmark failed."
                )
            }
        }
    }

    fun generateAudienceDiscovery(
        title: String,
        nicheTopic: String,
        countries: List<TargetCountry>,
        shortcode: String,
        saveToCampaignId: String? = null
    ) {
        if (nicheTopic.trim().length < 2) {
            _discoveryState.value = DiscoveryUiState.Error("Enter a niche or topic to discover communities.")
            return
        }
        val effectiveCountries = countries.ifEmpty { listOf(TargetCountry.USA, TargetCountry.UK) }

        viewModelScope.launch {
            _discoveryState.value = DiscoveryUiState.Loading
            val result = aiRepository.generateDiscoveryBlueprint(
                reelTitle = title.ifBlank { nicheTopic },
                nicheTopic = nicheTopic,
                targetCountries = effectiveCountries,
                reelShortcode = shortcode.ifBlank { "reel_draft" }
            )
            result.onSuccess { blueprint ->
                _discoveryState.value = DiscoveryUiState.Success(blueprint)
                if (!saveToCampaignId.isNullOrBlank()) {
                    val combinedRecommendations = buildString {
                        append(blueprint.organicSummary)
                        blueprint.countryTips.forEach { tip ->
                            append("\n\n${tip.country}: ${tip.localizationTip}")
                        }
                    }.take(2500)
                    repository.updateAiDiscovery(
                        userId = currentUserId,
                        campaignId = saveToCampaignId,
                        hashtags = blueprint.allHashtags,
                        communities = blueprint.allCommunities,
                        recommendations = combinedRecommendations,
                        peakWindow = blueprint.combinedPeakWindow
                    ).onSuccess {
                        _actionMessage.value = "Discovery blueprint saved to campaign."
                    }.onFailure { err ->
                        _actionMessage.value = "Blueprint generated, but save failed: ${err.localizedMessage}"
                    }
                }
            }.onFailure { err ->
                _discoveryState.value = DiscoveryUiState.Error(
                    err.localizedMessage ?: "Failed to generate organic audience discovery."
                )
            }
        }
    }

    fun saveManualVerifiedAnalytics(
        campaignId: String,
        totalViews: Long,
        usa: Long,
        uk: Long,
        germany: Long,
        canada: Long,
        australia: Long,
        topAgeGroup: String,
        femalePct: Long,
        malePct: Long,
        saves: Long,
        shares: Long
    ) {
        val countrySum = usa + uk + germany + canada + australia
        val effectiveTotal = maxOf(totalViews, countrySum)
        viewModelScope.launch {
            repository.updateVerifiedAnalytics(
                userId = currentUserId,
                campaignId = campaignId,
                source = AnalyticsSource.CREATOR_VERIFIED,
                totalVerifiedViews = effectiveTotal,
                viewsUsa = usa,
                viewsUk = uk,
                viewsGermany = germany,
                viewsCanada = canada,
                viewsAustralia = australia,
                topAgeGroup = topAgeGroup,
                audienceFemalePct = femalePct,
                audienceMalePct = malePct,
                savesCount = saves,
                sharesCount = shares
            ).onSuccess {
                _actionMessage.value = "Verified Instagram Insights saved."
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to save insights."
            }
        }
    }

    fun syncMetaGraphInsights(
        campaign: ReelCampaign,
        igMediaId: String,
        accessToken: String
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val apiResult = metaInsightsService.fetchAuthorizedMediaInsights(igMediaId, accessToken)
                apiResult.onSuccess { metrics ->
                    repository.updateVerifiedAnalytics(
                        userId = currentUserId,
                        campaignId = campaign.id,
                        source = AnalyticsSource.META_GRAPH_API,
                        totalVerifiedViews = metrics.totalViews,
                        viewsUsa = campaign.viewsUsa,
                        viewsUk = campaign.viewsUk,
                        viewsGermany = campaign.viewsGermany,
                        viewsCanada = campaign.viewsCanada,
                        viewsAustralia = campaign.viewsAustralia,
                        topAgeGroup = campaign.topAgeGroup,
                        audienceFemalePct = campaign.audienceFemalePct,
                        audienceMalePct = campaign.audienceMalePct,
                        savesCount = metrics.savesCount,
                        sharesCount = metrics.sharesCount
                    ).onSuccess {
                        _actionMessage.value = "Synced ${metrics.totalViews} verified plays from Meta Graph API."
                    }.onFailure { err ->
                        _actionMessage.value = err.localizedMessage ?: "Failed to save synced metrics."
                    }
                }.onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Meta Graph API sync failed."
                }
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun updateCampaignStatus(campaignId: String, newStatus: CampaignStatus) {
        viewModelScope.launch {
            repository.updateCampaignStatus(currentUserId, campaignId, newStatus)
                .onSuccess {
                    _actionMessage.value = "Campaign status updated to ${newStatus.name}."
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Failed to update status."
                }
        }
    }

    fun deleteCampaign(campaignId: String) {
        viewModelScope.launch {
            repository.deleteCampaign(currentUserId, campaignId)
                .onSuccess {
                    _actionMessage.value = "Campaign deleted."
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Failed to delete campaign."
                }
        }
    }

    fun updateProfilePreferences(
        creatorHandle: String,
        preferredCountries: List<String>,
        analyticsAuthorized: Boolean
    ) {
        viewModelScope.launch {
            repository.updateUserProfilePreferences(
                userId = currentUserId,
                creatorHandle = creatorHandle,
                preferredCountries = preferredCountries,
                analyticsAuthorized = analyticsAuthorized
            ).onSuccess {
                _actionMessage.value = "Creator preferences saved."
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to update profile."
            }
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    private companion object {
        const val TAG = "DashboardVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
