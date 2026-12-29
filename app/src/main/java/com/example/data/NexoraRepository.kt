package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AccentKey
import com.example.model.AppNotification
import com.example.model.ApplicationRecord
import com.example.model.ApplicationStatus
import com.example.model.CoverStyle
import com.example.model.LocationType
import com.example.model.NotificationType
import com.example.model.Opportunity
import com.example.model.OpportunityCategory
import com.example.model.OpportunityType
import com.example.model.PublicProfile
import com.example.model.SavedOpportunityRef
import com.example.model.UserSettings
import com.example.model.isValidHttpsUrl
import com.example.model.sanitizeHandle
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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

class NexoraRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.logAndRethrow(uid: String, operation: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, operation, path)
            }
            throw error
        }

    // --- REAL-TIME STREAMS ---

    fun observeOpportunities(currentUserId: String): Flow<List<Opportunity>> =
        db.collection("opportunities")
            .whereEqualTo("visibility", "PUBLIC")
            .limit(100)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Opportunity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(currentUserId, OperationType.LIST, "opportunities")

    fun observePublicProfiles(currentUserId: String): Flow<List<PublicProfile>> =
        db.collection("publicProfiles")
            .whereEqualTo("visibility", "PUBLIC")
            .limit(80)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .logAndRethrow(currentUserId, OperationType.LIST, "publicProfiles")

    fun observeMyApplications(userId: String): Flow<List<ApplicationRecord>> =
        db.collection("applications")
            .whereEqualTo("applicantId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ApplicationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(userId, OperationType.LIST, "applications")

    fun observeReceivedApplications(userId: String): Flow<List<ApplicationRecord>> =
        db.collection("applications")
            .whereEqualTo("ownerId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ApplicationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(userId, OperationType.LIST, "applications")

    fun observeSavedOpportunityIds(userId: String): Flow<Set<String>> = flow {
        val path = "users/$userId/savedOpportunities"
        emitAll(
            db.collection("users").document(userId).collection("savedOpportunities")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SavedOpportunityRef::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .mapNotNull { it.opportunityId.ifBlank { it.id }.takeIf { id -> id.isNotBlank() } }
                        .toSet()
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .limit(60)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeUserSettings(userId: String): Flow<UserSettings?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .logAndRethrow(userId, OperationType.GET, "users/$userId")

    // --- BOOTSTRAP & PROFILE ---

    suspend fun ensureUserInitialized(displayName: String, photoUrl: String?): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val settingsRef = db.collection("users").document(uid)
            val settingsSnap = settingsRef.get().await()
            if (!settingsSnap.exists()) {
                settingsRef.set(
                    mapOf(
                        "userId" to uid,
                        "darkTheme" to false,
                        "appAlerts" to true,
                        "oppAlerts" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                // Migrate legacy Pulse user doc cleanly if missing new fields
                val missingAppAlerts = settingsSnap.get("appAlerts") == null
                val missingOppAlerts = settingsSnap.get("oppAlerts") == null
                if (missingAppAlerts || missingOppAlerts) {
                    val patch = mutableMapOf<String, Any>(
                        "appAlerts" to (settingsSnap.getBoolean("appAlerts") ?: true),
                        "oppAlerts" to (settingsSnap.getBoolean("oppAlerts") ?: true),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    settingsRef.update(patch).await()
                }
            }

            docPath = "publicProfiles/$uid"
            val profileRef = db.collection("publicProfiles").document(uid)
            val profileSnap = profileRef.get().await()
            if (!profileSnap.exists() || profileSnap.get("headline") == null) {
                val safeName = displayName.trim().ifBlank { "Member" }.take(50)
                val safeHandle = sanitizeHandle(safeName, uid)
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "handle" to safeHandle,
                    "headline" to "Builder & Collaborator",
                    "bio" to "Exploring digital opportunities and partnerships on NEXORA.",
                    "skills" to listOf("Strategy", "Collaboration"),
                    "location" to "Global Remote",
                    "photoUrl" to photoUrl?.trim()?.takeIf { isValidHttpsUrl(it) },
                    "accentKey" to AccentKey.PURPLE.name,
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                profileRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        handle: String,
        headline: String,
        bio: String,
        location: String?,
        skills: List<String>,
        accentKey: AccentKey,
        photoUrl: String?
    ): Result<Unit> {
        var docPath = "publicProfiles/unknown"
        return try {
            val uid = requireUserId()
            docPath = "publicProfiles/$uid"
            val cleanName = displayName.trim()
            require(cleanName.length in 1..50) { "Display name must be 1 to 50 characters." }
            val updates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "handle" to sanitizeHandle(handle, uid),
                "headline" to headline.trim().take(90),
                "bio" to bio.trim().take(280),
                "skills" to skills.take(12),
                "accentKey" to accentKey.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanLoc = location?.trim()?.take(60)
            if (!cleanLoc.isNullOrEmpty()) {
                updates["location"] = cleanLoc
            }
            if (isValidHttpsUrl(photoUrl)) {
                updates["photoUrl"] = photoUrl!!.trim()
            }
            db.collection("publicProfiles").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(
        darkTheme: Boolean? = null,
        appAlerts: Boolean? = null,
        oppAlerts: Boolean? = null
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (darkTheme != null) updates["darkTheme"] = darkTheme
            if (appAlerts != null) updates["appAlerts"] = appAlerts
            if (oppAlerts != null) updates["oppAlerts"] = oppAlerts
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- OPPORTUNITIES ---

    suspend fun createOpportunity(
        authorProfile: PublicProfile,
        title: String,
        organization: String,
        description: String,
        category: OpportunityCategory,
        locationType: LocationType,
        location: String,
        opportunityType: OpportunityType,
        skills: List<String>,
        deadlineMillis: Long,
        coverStyle: CoverStyle,
        imageUrl: String?
    ): Result<String> {
        var docPath = "opportunities"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanOrg = organization.trim()
            val cleanDesc = description.trim()
            val cleanLocation = location.trim().ifBlank { locationType.label }
            require(cleanTitle.length in 3..90) { "Title must be 3 to 90 characters." }
            require(cleanOrg.length in 1..60) { "Organization must be 1 to 60 characters." }
            require(cleanDesc.length in 10..1500) { "Description must be at least 10 characters." }
            require(deadlineMillis > 0L) { "Please select a valid deadline." }
            val cleanImageUrl = imageUrl?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanImageUrl != null) {
                require(isValidHttpsUrl(cleanImageUrl)) { "Cover image URL must start with https://" }
            }

            val oppRef = db.collection("opportunities").document()
            val notifRef = db.collection("users").document(uid).collection("notifications").document()
            docPath = oppRef.path

            val payload = mutableMapOf<String, Any?>(
                "authorId" to uid,
                "authorName" to authorProfile.displayName.ifBlank { "Member" }.take(50),
                "organization" to cleanOrg,
                "title" to cleanTitle,
                "description" to cleanDesc,
                "category" to category.name,
                "locationType" to locationType.name,
                "location" to cleanLocation.take(60),
                "opportunityType" to opportunityType.name,
                "skills" to skills.take(10),
                "deadlineMillis" to deadlineMillis,
                "imageUrl" to cleanImageUrl,
                "coverStyle" to coverStyle.name,
                "visibility" to "PUBLIC",
                "applicantsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val notifPayload = mapOf(
                "recipientId" to uid,
                "actorId" to uid,
                "actorName" to authorProfile.displayName.ifBlank { "You" }.take(50),
                "type" to NotificationType.OPPORTUNITY_LIVE.name,
                "opportunityId" to oppRef.id,
                "snippet" to "Published \"$cleanTitle\" at $cleanOrg".take(160),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            db.runBatch { batch ->
                batch.set(oppRef, payload)
                batch.set(notifRef, notifPayload)
            }.await()
            Result.success(oppRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteOpportunity(opportunityId: String): Result<Unit> {
        var docPath = "opportunities/$opportunityId"
        return try {
            requireUserId()
            db.collection("opportunities").document(opportunityId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleSaveOpportunity(opportunityId: String, currentlySaved: Boolean): Result<Unit> {
        var docPath = "users/unknown/savedOpportunities/$opportunityId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("savedOpportunities").document(opportunityId)
            docPath = ref.path
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "opportunityId" to opportunityId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- APPLICATIONS ---

    suspend fun submitApplication(
        opportunity: Opportunity,
        applicantProfile: PublicProfile,
        coverNote: String,
        portfolioUrl: String?
    ): Result<Unit> {
        val oppId = opportunity.id
        var docPath = "applications"
        return try {
            val uid = requireUserId()
            val cleanNote = coverNote.trim()
            require(cleanNote.length in 5..600) { "Cover note must be 5 to 600 characters." }
            val cleanPortfolio = portfolioUrl?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanPortfolio != null) {
                require(isValidHttpsUrl(cleanPortfolio)) { "Portfolio link must start with https://" }
            }

            val appId = "${oppId}_$uid"
            val appRef = db.collection("applications").document(appId)
            val oppRef = db.collection("opportunities").document(oppId)
            val selfNotifRef = db.collection("users").document(uid).collection("notifications").document()
            val ownerNotifRef = if (opportunity.authorId != uid) {
                db.collection("users").document(opportunity.authorId).collection("notifications").document()
            } else {
                null
            }
            docPath = appRef.path

            val appPayload = mutableMapOf<String, Any?>(
                "applicantId" to uid,
                "applicantName" to applicantProfile.displayName.ifBlank { "Applicant" }.take(50),
                "applicantHandle" to sanitizeHandle(applicantProfile.handle, uid),
                "applicantHeadline" to applicantProfile.headline.take(90),
                "opportunityId" to oppId,
                "opportunityTitle" to opportunity.title.take(90),
                "organization" to opportunity.organization.take(60),
                "ownerId" to opportunity.authorId,
                "coverNote" to cleanNote,
                "portfolioUrl" to cleanPortfolio,
                "status" to ApplicationStatus.SUBMITTED.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val selfNotif = mapOf(
                "recipientId" to uid,
                "actorId" to uid,
                "actorName" to applicantProfile.displayName.ifBlank { "You" }.take(50),
                "type" to NotificationType.APPLICATION_SENT.name,
                "opportunityId" to oppId,
                "snippet" to "Applied to \"${opportunity.title}\" at ${opportunity.organization}".take(160),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            db.runBatch { batch ->
                batch.set(appRef, appPayload)
                batch.update(
                    oppRef,
                    mapOf(
                        "applicantsCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(selfNotifRef, selfNotif)
                if (ownerNotifRef != null) {
                    batch.set(
                        ownerNotifRef,
                        mapOf(
                            "recipientId" to opportunity.authorId,
                            "actorId" to uid,
                            "actorName" to applicantProfile.displayName.ifBlank { "Someone" }.take(50),
                            "type" to NotificationType.APPLICATION_RECEIVED.name,
                            "opportunityId" to oppId,
                            "snippet" to "Applied for \"${opportunity.title}\"".take(160),
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun withdrawApplication(application: ApplicationRecord): Result<Unit> {
        var docPath = "applications/${application.id}"
        return try {
            val uid = requireUserId()
            check(application.applicantId == uid) { "Only the applicant can withdraw." }
            val appRef = db.collection("applications").document(application.id)
            val oppRef = db.collection("opportunities").document(application.opportunityId)
            docPath = appRef.path

            db.runBatch { batch ->
                batch.delete(appRef)
                batch.update(
                    oppRef,
                    mapOf(
                        "applicantsCount" to FieldValue.increment(-1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateApplicationStatus(
        application: ApplicationRecord,
        newStatus: ApplicationStatus,
        reviewerName: String
    ): Result<Unit> {
        var docPath = "applications/${application.id}"
        return try {
            val uid = requireUserId()
            val appRef = db.collection("applications").document(application.id)
            docPath = appRef.path
            val notifRef = if (application.applicantId != uid) {
                db.collection("users").document(application.applicantId).collection("notifications").document()
            } else null

            db.runBatch { batch ->
                batch.update(
                    appRef,
                    mapOf(
                        "status" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (notifRef != null) {
                    batch.set(
                        notifRef,
                        mapOf(
                            "recipientId" to application.applicantId,
                            "actorId" to uid,
                            "actorName" to reviewerName.ifBlank { "Owner" }.take(50),
                            "type" to NotificationType.STATUS_UPDATE.name,
                            "opportunityId" to application.opportunityId,
                            "snippet" to "Application for \"${application.opportunityTitle}\" is now ${newStatus.label}".take(160),
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- NOTIFICATIONS ---

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        var docPath = "users/unknown/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("notifications").document(notificationId)
            docPath = ref.path
            ref.update(mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(unreadIds: List<String>): Result<Unit> {
        var docPath = "users/unknown/notifications"
        return try {
            val uid = requireUserId()
            if (unreadIds.isEmpty()) return Result.success(Unit)
            docPath = "users/$uid/notifications"
            db.runBatch { batch ->
                unreadIds.take(400).forEach { id ->
                    val ref = db.collection("users").document(uid).collection("notifications").document(id)
                    batch.update(ref, mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp()))
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> {
        var docPath = "users/unknown/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("notifications").document(notificationId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
