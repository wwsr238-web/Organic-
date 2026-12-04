package com.example.data

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.AnalyticsSource
import com.example.model.CampaignStatus
import com.example.model.ReelCampaign
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CampaignRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user access." }
        return uid
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        userId: String,
        displayName: String,
        email: String
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
            val existingSnap = docRef.get().await()
            if (!existingSnap.exists()) {
                val safeName = displayName.trim().ifEmpty { "Creator" }.take(80)
                val safeEmail = email.trim().take(120)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "preferredCountries" to listOf("USA", "UK", "Germany", "Canada", "Australia"),
                    "analyticsAuthorized" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfilePreferences(
        userId: String,
        creatorHandle: String,
        preferredCountries: List<String>,
        analyticsAuthorized: Boolean
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeHandle = creatorHandle.trim().take(40)
            val safeCountries = preferredCountries.distinct().take(5)
            val updates = mapOf(
                "creatorHandle" to safeHandle,
                "preferredCountries" to safeCountries,
                "analyticsAuthorized" to analyticsAuthorized,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeCampaigns(userId: String): Flow<List<ReelCampaign>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/campaigns"
        emitAll(
            db.collection("users").document(uid).collection("campaigns")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ReelCampaign::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createCampaign(
        userId: String,
        reelUrl: String,
        reelShortcode: String,
        title: String,
        nicheTopic: String,
        targetCountries: List<String>,
        cdnEdgeRegion: String,
        cdnLatencyMs: Long,
        cdnVerified: Boolean
    ): Result<String> {
        var docPath = "users/$userId/campaigns"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim().take(120)
            val cleanNiche = nicheTopic.trim().take(160)
            val cleanCountries = targetCountries.distinct().take(5)
            require(cleanTitle.length >= 2) { "Title must be at least 2 characters." }
            require(cleanNiche.length >= 2) { "Niche topic must be at least 2 characters." }
            require(cleanCountries.isNotEmpty()) { "Select at least one target country." }
            require(reelUrl.startsWith("https://")) { "Reel URL must use HTTPS." }

            val docRef = db.collection("users").document(uid).collection("campaigns").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "reelUrl" to reelUrl.take(500),
                "reelShortcode" to reelShortcode.take(64),
                "title" to cleanTitle,
                "nicheTopic" to cleanNiche,
                "targetCountries" to cleanCountries,
                "status" to CampaignStatus.ACTIVE.name,
                "cdnEdgeRegion" to cdnEdgeRegion.ifBlank { "Global Anycast" }.take(64),
                "cdnLatencyMs" to cdnLatencyMs.coerceIn(0L, 60_000L),
                "cdnVerified" to cdnVerified,
                "aiHashtags" to emptyList<String>(),
                "aiCommunities" to emptyList<String>(),
                "aiRecommendations" to "",
                "aiPeakWindow" to "",
                "analyticsSource" to AnalyticsSource.NONE.name,
                "totalVerifiedViews" to 0L,
                "viewsUsa" to 0L,
                "viewsUk" to 0L,
                "viewsGermany" to 0L,
                "viewsCanada" to 0L,
                "viewsAustralia" to 0L,
                "topAgeGroup" to "",
                "audienceFemalePct" to 0L,
                "audienceMalePct" to 0L,
                "savesCount" to 0L,
                "sharesCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCdnTelemetry(
        userId: String,
        campaignId: String,
        cdnEdgeRegion: String,
        cdnLatencyMs: Long,
        cdnVerified: Boolean
    ): Result<Unit> {
        val docPath = "users/$userId/campaigns/$campaignId"
        return try {
            val uid = requireUserId(userId)
            require(campaignId.isNotBlank()) { "Campaign ID required." }
            db.collection("users").document(uid).collection("campaigns").document(campaignId)
                .update(
                    mapOf(
                        "cdnEdgeRegion" to cdnEdgeRegion.ifBlank { "Global Anycast" }.take(64),
                        "cdnLatencyMs" to cdnLatencyMs.coerceIn(0L, 60_000L),
                        "cdnVerified" to cdnVerified,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAiDiscovery(
        userId: String,
        campaignId: String,
        hashtags: List<String>,
        communities: List<String>,
        recommendations: String,
        peakWindow: String
    ): Result<Unit> {
        val docPath = "users/$userId/campaigns/$campaignId"
        return try {
            val uid = requireUserId(userId)
            require(campaignId.isNotBlank()) { "Campaign ID required." }
            db.collection("users").document(uid).collection("campaigns").document(campaignId)
                .update(
                    mapOf(
                        "aiHashtags" to hashtags.take(25),
                        "aiCommunities" to communities.take(15),
                        "aiRecommendations" to recommendations.take(2500),
                        "aiPeakWindow" to peakWindow.take(160),
                        "status" to CampaignStatus.ACTIVE.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateVerifiedAnalytics(
        userId: String,
        campaignId: String,
        source: AnalyticsSource,
        totalVerifiedViews: Long,
        viewsUsa: Long,
        viewsUk: Long,
        viewsGermany: Long,
        viewsCanada: Long,
        viewsAustralia: Long,
        topAgeGroup: String,
        audienceFemalePct: Long,
        audienceMalePct: Long,
        savesCount: Long,
        sharesCount: Long
    ): Result<Unit> {
        val docPath = "users/$userId/campaigns/$campaignId"
        return try {
            val uid = requireUserId(userId)
            require(campaignId.isNotBlank()) { "Campaign ID required." }
            db.collection("users").document(uid).collection("campaigns").document(campaignId)
                .update(
                    mapOf(
                        "analyticsSource" to source.name,
                        "totalVerifiedViews" to totalVerifiedViews.coerceAtLeast(0L),
                        "viewsUsa" to viewsUsa.coerceAtLeast(0L),
                        "viewsUk" to viewsUk.coerceAtLeast(0L),
                        "viewsGermany" to viewsGermany.coerceAtLeast(0L),
                        "viewsCanada" to viewsCanada.coerceAtLeast(0L),
                        "viewsAustralia" to viewsAustralia.coerceAtLeast(0L),
                        "topAgeGroup" to topAgeGroup.trim().take(40),
                        "audienceFemalePct" to audienceFemalePct.coerceIn(0L, 100L),
                        "audienceMalePct" to audienceMalePct.coerceIn(0L, 100L),
                        "savesCount" to savesCount.coerceAtLeast(0L),
                        "sharesCount" to sharesCount.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCampaignStatus(
        userId: String,
        campaignId: String,
        newStatus: CampaignStatus
    ): Result<Unit> {
        val docPath = "users/$userId/campaigns/$campaignId"
        return try {
            val uid = requireUserId(userId)
            require(campaignId.isNotBlank()) { "Campaign ID required." }
            db.collection("users").document(uid).collection("campaigns").document(campaignId)
                .update(
                    mapOf(
                        "status" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCampaign(userId: String, campaignId: String): Result<Unit> {
        val docPath = "users/$userId/campaigns/$campaignId"
        return try {
            val uid = requireUserId(userId)
            require(campaignId.isNotBlank()) { "Campaign ID required." }
            db.collection("users").document(uid).collection("campaigns").document(campaignId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
