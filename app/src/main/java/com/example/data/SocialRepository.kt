package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AccentKey
import com.example.model.AppNotification
import com.example.model.CardStyle
import com.example.model.Comment
import com.example.model.FollowingRef
import com.example.model.NotificationType
import com.example.model.Post
import com.example.model.PostRef
import com.example.model.PrivateUserPrefs
import com.example.model.PublicProfile
import com.example.model.Story
import com.example.model.TopicCategory
import com.example.model.isValidHttpsUrl
import com.example.model.sanitizeHandle
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SocialRepository(private val db: FirebaseFirestore) {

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

    fun observePosts(currentUserId: String): Flow<List<Post>> =
        db.collection("posts")
            .whereEqualTo("visibility", "PUBLIC")
            .limit(80)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(currentUserId, OperationType.LIST, "posts")

    fun observeStories(currentUserId: String): Flow<List<Story>> =
        db.collection("stories")
            .whereEqualTo("visibility", "PUBLIC")
            .limit(40)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(currentUserId, OperationType.LIST, "stories")

    fun observePublicProfiles(currentUserId: String): Flow<List<PublicProfile>> =
        db.collection("publicProfiles")
            .whereEqualTo("visibility", "PUBLIC")
            .limit(80)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.followersCount }
            }
            .logAndRethrow(currentUserId, OperationType.LIST, "publicProfiles")

    fun observeComments(currentUserId: String, postId: String): Flow<List<Comment>> =
        db.collection("posts")
            .document(postId)
            .collection("comments")
            .whereEqualTo("postId", postId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(currentUserId, OperationType.LIST, "posts/$postId/comments")

    fun observeLikedPostIds(userId: String): Flow<Set<String>> = flow {
        val path = "users/$userId/likedPosts"
        emitAll(
            db.collection("users").document(userId).collection("likedPosts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PostRef::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .mapNotNull { ref -> ref.postId.ifBlank { ref.id }.takeIf { it.isNotBlank() } }
                        .toSet()
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeSavedPostIds(userId: String): Flow<Set<String>> = flow {
        val path = "users/$userId/savedPosts"
        emitAll(
            db.collection("users").document(userId).collection("savedPosts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PostRef::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .mapNotNull { ref -> ref.postId.ifBlank { ref.id }.takeIf { it.isNotBlank() } }
                        .toSet()
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeFollowingIds(userId: String): Flow<Set<String>> = flow {
        val path = "users/$userId/following"
        emitAll(
            db.collection("users").document(userId).collection("following")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FollowingRef::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .mapNotNull { ref -> ref.targetUserId.ifBlank { ref.id }.takeIf { it.isNotBlank() } }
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

    fun observeUserPrefs(userId: String): Flow<PrivateUserPrefs?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(PrivateUserPrefs::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .logAndRethrow(userId, OperationType.GET, "users/$userId")

    // --- BOOTSTRAP & PROFILE ---

    suspend fun ensureUserInitialized(
        displayName: String,
        photoUrl: String?
    ): Result<Unit> {
        var docPath = "publicProfiles/unknown"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val prefsRef = db.collection("users").document(uid)
            val prefsSnap = prefsRef.get().await()
            if (!prefsSnap.exists()) {
                prefsRef.set(
                    mapOf(
                        "userId" to uid,
                        "darkTheme" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            docPath = "publicProfiles/$uid"
            val profileRef = db.collection("publicProfiles").document(uid)
            val profileSnap = profileRef.get().await()
            if (!profileSnap.exists()) {
                val safeName = displayName.trim().ifBlank { "Creator" }.take(40)
                val safeHandle = sanitizeHandle(safeName, uid)
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "handle" to safeHandle,
                    "bio" to "Sharing moments in real time on Pulse.",
                    "photoUrl" to photoUrl?.trim()?.takeIf { isValidHttpsUrl(it) },
                    "accentKey" to AccentKey.CORAL.name,
                    "visibility" to "PUBLIC",
                    "postsCount" to 0L,
                    "followersCount" to 0L,
                    "followingCount" to 0L,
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
        bio: String,
        accentKey: AccentKey,
        photoUrl: String?
    ): Result<Unit> {
        var docPath = "publicProfiles/unknown"
        return try {
            val uid = requireUserId()
            docPath = "publicProfiles/$uid"
            val cleanName = displayName.trim()
            require(cleanName.length in 1..40) { "Display name must be 1 to 40 characters." }
            val cleanHandle = sanitizeHandle(handle, uid)
            require(cleanHandle.length in 2..24) { "Handle must be 2 to 24 characters." }
            val cleanBio = bio.trim().take(180)
            val updates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "handle" to cleanHandle,
                "bio" to cleanBio,
                "accentKey" to accentKey.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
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

    suspend fun updateDarkTheme(darkTheme: Boolean): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "darkTheme" to darkTheme,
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

    // --- POSTS ---

    suspend fun createPost(
        authorProfile: PublicProfile,
        caption: String,
        topic: TopicCategory,
        cardStyle: CardStyle,
        location: String?,
        imageUrl: String?
    ): Result<String> {
        var docPath = "posts"
        return try {
            val uid = requireUserId()
            val cleanCaption = caption.trim()
            require(cleanCaption.length in 1..500) { "Caption must be 1 to 500 characters." }
            val cleanLocation = location?.trim()?.takeIf { it.isNotEmpty() }?.take(48)
            val cleanImageUrl = imageUrl?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanImageUrl != null) {
                require(isValidHttpsUrl(cleanImageUrl)) { "Image URL must start with https://" }
            }

            val postRef = db.collection("posts").document()
            val profileRef = db.collection("publicProfiles").document(uid)
            docPath = postRef.path

            val payload = mutableMapOf<String, Any?>(
                "authorId" to uid,
                "authorName" to authorProfile.displayName.trim().ifBlank { "Creator" }.take(40),
                "authorHandle" to sanitizeHandle(authorProfile.handle, uid),
                "authorPhotoUrl" to authorProfile.photoUrl?.takeIf { isValidHttpsUrl(it) },
                "authorAccentKey" to authorProfile.resolvedAccent().name,
                "caption" to cleanCaption,
                "imageUrl" to cleanImageUrl,
                "cardStyle" to cardStyle.name,
                "topic" to topic.name,
                "location" to cleanLocation,
                "visibility" to "PUBLIC",
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.runBatch { batch ->
                batch.set(postRef, payload)
                batch.update(
                    profileRef,
                    mapOf(
                        "postsCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(postRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        var docPath = "posts/$postId"
        return try {
            val uid = requireUserId()
            require(postId.isNotBlank()) { "Post ID must not be blank." }
            val postRef = db.collection("posts").document(postId)
            val profileRef = db.collection("publicProfiles").document(uid)
            docPath = postRef.path
            val snap = profileRef.get().await()
            val currentPostsCount = snap.getLong("postsCount") ?: 0L

            db.runBatch { batch ->
                batch.delete(postRef)
                if (currentPostsCount > 0L) {
                    batch.update(
                        profileRef,
                        mapOf(
                            "postsCount" to FieldValue.increment(-1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(
        post: Post,
        currentlyLiked: Boolean,
        actorProfile: PublicProfile
    ): Result<Unit> {
        val postId = post.id
        var docPath = "posts/$postId"
        return try {
            val uid = requireUserId()
            require(postId.isNotBlank()) { "Post ID must not be blank." }
            val postRef = db.collection("posts").document(postId)
            val likeEdgeRef = postRef.collection("likes").document(uid)
            val userLikeRef = db.collection("users").document(uid).collection("likedPosts").document(postId)

            val shouldNotify = !currentlyLiked && post.authorId != uid
            val notifRef = if (shouldNotify) {
                db.collection("users").document(post.authorId).collection("notifications").document()
            } else {
                null
            }

            db.runBatch { batch ->
                if (currentlyLiked) {
                    batch.delete(likeEdgeRef)
                    batch.delete(userLikeRef)
                    batch.update(
                        postRef,
                        mapOf(
                            "likesCount" to FieldValue.increment(-1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        likeEdgeRef,
                        mapOf(
                            "userId" to uid,
                            "postId" to postId,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.set(
                        userLikeRef,
                        mapOf(
                            "postId" to postId,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.update(
                        postRef,
                        mapOf(
                            "likesCount" to FieldValue.increment(1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (notifRef != null) {
                        val notifPayload = mutableMapOf<String, Any?>(
                            "recipientId" to post.authorId,
                            "actorId" to uid,
                            "actorName" to actorProfile.displayName.ifBlank { "Someone" }.take(40),
                            "actorHandle" to sanitizeHandle(actorProfile.handle, uid),
                            "actorPhotoUrl" to actorProfile.photoUrl?.takeIf { isValidHttpsUrl(it) },
                            "type" to NotificationType.LIKE.name,
                            "postId" to postId,
                            "snippet" to post.caption.take(100),
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        ).filterValues { it != null } as Map<String, Any>
                        batch.set(notifRef, notifPayload)
                    }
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

    suspend fun toggleSave(postId: String, currentlySaved: Boolean): Result<Unit> {
        var docPath = "users/unknown/savedPosts/$postId"
        return try {
            val uid = requireUserId()
            require(postId.isNotBlank()) { "Post ID must not be blank." }
            val savedRef = db.collection("users").document(uid).collection("savedPosts").document(postId)
            docPath = savedRef.path
            if (currentlySaved) {
                savedRef.delete().await()
            } else {
                savedRef.set(
                    mapOf(
                        "postId" to postId,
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

    // --- COMMENTS ---

    suspend fun addComment(
        post: Post,
        actorProfile: PublicProfile,
        text: String
    ): Result<Unit> {
        val postId = post.id
        var docPath = "posts/$postId/comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim()
            require(cleanText.length in 1..280) { "Comment must be 1 to 280 characters." }
            val postRef = db.collection("posts").document(postId)
            val commentRef = postRef.collection("comments").document()
            docPath = commentRef.path

            val commentPayload = mutableMapOf<String, Any?>(
                "postId" to postId,
                "authorId" to uid,
                "authorName" to actorProfile.displayName.ifBlank { "Creator" }.take(40),
                "authorHandle" to sanitizeHandle(actorProfile.handle, uid),
                "authorPhotoUrl" to actorProfile.photoUrl?.takeIf { isValidHttpsUrl(it) },
                "authorAccentKey" to actorProfile.resolvedAccent().name,
                "text" to cleanText,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val notifRef = if (post.authorId != uid) {
                db.collection("users").document(post.authorId).collection("notifications").document()
            } else {
                null
            }

            db.runBatch { batch ->
                batch.set(commentRef, commentPayload)
                batch.update(
                    postRef,
                    mapOf(
                        "commentsCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (notifRef != null) {
                    val notifPayload = mutableMapOf<String, Any?>(
                        "recipientId" to post.authorId,
                        "actorId" to uid,
                        "actorName" to actorProfile.displayName.ifBlank { "Someone" }.take(40),
                        "actorHandle" to sanitizeHandle(actorProfile.handle, uid),
                        "actorPhotoUrl" to actorProfile.photoUrl?.takeIf { isValidHttpsUrl(it) },
                        "type" to NotificationType.COMMENT.name,
                        "postId" to postId,
                        "snippet" to cleanText.take(100),
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                    batch.set(notifRef, notifPayload)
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

    suspend fun deleteComment(postId: String, commentId: String): Result<Unit> {
        var docPath = "posts/$postId/comments/$commentId"
        return try {
            requireUserId()
            val postRef = db.collection("posts").document(postId)
            val commentRef = postRef.collection("comments").document(commentId)
            docPath = commentRef.path
            db.runBatch { batch ->
                batch.delete(commentRef)
                batch.update(
                    postRef,
                    mapOf(
                        "commentsCount" to FieldValue.increment(-1),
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

    // --- STORIES ---

    suspend fun createStory(
        authorProfile: PublicProfile,
        text: String,
        cardStyle: CardStyle
    ): Result<String> {
        var docPath = "stories"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim()
            require(cleanText.length in 1..180) { "Story must be 1 to 180 characters." }
            val storyRef = db.collection("stories").document()
            docPath = storyRef.path
            val payload = mutableMapOf<String, Any?>(
                "authorId" to uid,
                "authorName" to authorProfile.displayName.ifBlank { "Creator" }.take(40),
                "authorHandle" to sanitizeHandle(authorProfile.handle, uid),
                "authorPhotoUrl" to authorProfile.photoUrl?.takeIf { isValidHttpsUrl(it) },
                "authorAccentKey" to authorProfile.resolvedAccent().name,
                "text" to cleanText,
                "cardStyle" to cardStyle.name,
                "visibility" to "PUBLIC",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            storyRef.set(payload).await()
            Result.success(storyRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        var docPath = "stories/$storyId"
        return try {
            requireUserId()
            db.collection("stories").document(storyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- FOLLOWS ---

    suspend fun toggleFollow(
        targetUserId: String,
        currentlyFollowing: Boolean,
        actorProfile: PublicProfile
    ): Result<Unit> {
        var docPath = "publicProfiles/$targetUserId"
        return try {
            val uid = requireUserId()
            require(targetUserId.isNotBlank() && targetUserId != uid) { "Invalid follow target." }
            val targetProfileRef = db.collection("publicProfiles").document(targetUserId)
            val followerEdgeRef = targetProfileRef.collection("followers").document(uid)
            val myFollowingRef = db.collection("users").document(uid).collection("following").document(targetUserId)
            val myProfileRef = db.collection("publicProfiles").document(uid)

            val notifRef = if (!currentlyFollowing) {
                db.collection("users").document(targetUserId).collection("notifications").document()
            } else {
                null
            }

            db.runBatch { batch ->
                if (currentlyFollowing) {
                    batch.delete(followerEdgeRef)
                    batch.delete(myFollowingRef)
                    batch.update(
                        targetProfileRef,
                        mapOf(
                            "followersCount" to FieldValue.increment(-1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.update(
                        myProfileRef,
                        mapOf(
                            "followingCount" to FieldValue.increment(-1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        followerEdgeRef,
                        mapOf(
                            "followerId" to uid,
                            "targetUserId" to targetUserId,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.set(
                        myFollowingRef,
                        mapOf(
                            "targetUserId" to targetUserId,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.update(
                        targetProfileRef,
                        mapOf(
                            "followersCount" to FieldValue.increment(1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.update(
                        myProfileRef,
                        mapOf(
                            "followingCount" to FieldValue.increment(1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (notifRef != null) {
                        val notifPayload = mutableMapOf<String, Any?>(
                            "recipientId" to targetUserId,
                            "actorId" to uid,
                            "actorName" to actorProfile.displayName.ifBlank { "Someone" }.take(40),
                            "actorHandle" to sanitizeHandle(actorProfile.handle, uid),
                            "actorPhotoUrl" to actorProfile.photoUrl?.takeIf { isValidHttpsUrl(it) },
                            "type" to NotificationType.FOLLOW.name,
                            "snippet" to "Started following you",
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        ).filterValues { it != null } as Map<String, Any>
                        batch.set(notifRef, notifPayload)
                    }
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
            ref.update(
                mapOf(
                    "read" to true,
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

    suspend fun markAllNotificationsRead(unreadIds: List<String>): Result<Unit> {
        var docPath = "users/unknown/notifications"
        return try {
            val uid = requireUserId()
            if (unreadIds.isEmpty()) return Result.success(Unit)
            docPath = "users/$uid/notifications"
            db.runBatch { batch ->
                unreadIds.take(400).forEach { id ->
                    val ref = db.collection("users").document(uid).collection("notifications").document(id)
                    batch.update(
                        ref,
                        mapOf(
                            "read" to true,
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
}
