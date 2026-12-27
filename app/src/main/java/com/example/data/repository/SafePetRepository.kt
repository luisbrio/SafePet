package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AnimalType
import com.example.data.model.PetPost
import com.example.data.model.PostCategory
import com.example.data.model.PostComment
import com.example.data.model.PostReport
import com.example.data.model.ReportReason
import com.example.data.model.UserProfile
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.data.storage.FirestoreInlineMediaStorage
import com.example.util.ExpirationState
import com.example.util.PostExpirationPolicy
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

class SafePetRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    ),
    Firebase.auth,
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("Debes iniciar sesión con Google para continuar.")
  }

  private fun currentDisplayName(): String {
    val raw = auth.currentUser?.displayName?.trim()
    return if (!raw.isNullOrBlank()) raw.take(60) else "Amante Animal"
  }

  fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
    val path = "$COLLECTION_USERS/$userId"
    emitAll(
      db.collection(COLLECTION_USERS)
        .document(userId)
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(
              UserProfile::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          } else {
            null
          }
        }
        .catch { error ->
          logFlowError(error, OperationType.GET, path, userId)
          throw error
        }
    )
  }

  suspend fun ensureUserProfile(
    displayName: String? = null,
    photoUrl: String? = null,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val docRef = db.collection(COLLECTION_USERS).document(uid)
    val publicRef = db.collection(COLLECTION_PUBLIC_PROFILES).document(uid)
    val safeName =
      (displayName?.trim()?.takeIf { it.isNotEmpty() } ?: currentDisplayName()).take(60)
    val safePhoto = photoUrl?.take(500)?.takeIf { it.isNotBlank() }
    try {
      val existing = docRef.get().await()
      if (!existing.exists()) {
        val payload =
          buildMap<String, Any> {
            put("userId", uid)
            put("displayName", safeName)
            safePhoto?.let { put("photoUrl", it) }
            put("notificationsEnabled", true)
            put("alertRadiusKm", 5L)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
          }
        docRef.set(payload).await()
      }
      val resolvedName =
        existing.getString("displayName")?.trim()?.takeIf { it.isNotEmpty() } ?: safeName
      val resolvedPhoto =
        safePhoto ?: existing.getString("photoUrl")?.take(500)?.takeIf { it.isNotBlank() }
      val publicExisting = publicRef.get().await()
      if (!publicExisting.exists()) {
        val publicPayload =
          buildMap<String, Any> {
            put("userId", uid)
            put("displayName", resolvedName)
            resolvedPhoto?.let { put("photoUrl", it) }
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
          }
        publicRef.set(publicPayload).await()
      } else {
        val currentPubName = publicExisting.getString("displayName")
        val currentPubPhoto = publicExisting.getString("photoUrl")
        if (currentPubName != resolvedName || (resolvedPhoto != null && currentPubPhoto != resolvedPhoto)) {
          val pubUpdates = buildMap<String, Any> {
            put("displayName", resolvedName)
            resolvedPhoto?.let { put("photoUrl", it) }
            put("updatedAt", FieldValue.serverTimestamp())
          }
          publicRef.update(pubUpdates).await()
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  suspend fun updateProfilePreferences(
    displayName: String? = null,
    neighborhood: String? = null,
    notificationsEnabled: Boolean? = null,
    alertRadiusKm: Int? = null,
    lastKnownLat: Double? = null,
    lastKnownLng: Double? = null,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val docRef = db.collection(COLLECTION_USERS).document(uid)
    val publicRef = db.collection(COLLECTION_PUBLIC_PROFILES).document(uid)
    try {
      val cleanName = displayName?.trim()?.takeIf { it.isNotEmpty() }?.take(60)
      val updates = buildMap<String, Any> {
        cleanName?.let { put("displayName", it) }
        neighborhood?.trim()?.let { put("neighborhood", it.take(100)) }
        notificationsEnabled?.let { put("notificationsEnabled", it) }
        alertRadiusKm?.let { put("alertRadiusKm", it.coerceIn(1, 50).toLong()) }
        if (lastKnownLat != null && lastKnownLng != null) {
          put("lastKnownLat", lastKnownLat.coerceIn(-90.0, 90.0))
          put("lastKnownLng", lastKnownLng.coerceIn(-180.0, 180.0))
        }
        put("updatedAt", FieldValue.serverTimestamp())
      }
      docRef.update(updates).await()
      if (cleanName != null) {
        val pubSnap = publicRef.get().await()
        if (pubSnap.exists()) {
          publicRef.update(
            mapOf(
              "displayName" to cleanName,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        } else {
          val pubPayload = buildMap<String, Any> {
            put("userId", uid)
            put("displayName", cleanName)
            auth.currentUser?.photoUrl?.toString()?.take(500)?.takeIf { it.isNotBlank() }
              ?.let { put("photoUrl", it) }
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
          }
          publicRef.set(pubPayload).await()
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  fun observeCommunityPosts(): Flow<List<PetPost>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection(COLLECTION_POSTS)
        .whereIn("status", listOf("active", "resolved"))
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(PetPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, COLLECTION_POSTS, uid)
          throw error
        }
    )
  }

  suspend fun fetchRecentActivePostsOnce(): Result<List<PetPost>> = runCatching {
    requireUserId()
    try {
      db.collection(COLLECTION_POSTS)
        .whereIn("status", listOf("active", "resolved"))
        .get()
        .await()
        .toObjects(PetPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, COLLECTION_POSTS)
      throw e
    }
  }

  suspend fun createPost(
    category: PostCategory,
    animalType: AnimalType,
    title: String,
    description: String,
    latitude: Double,
    longitude: Double,
    locationLabel: String,
    isManualLocation: Boolean,
    mediaType: String = "none",
    mediaBase64: String? = null,
    thumbnailBase64: String? = null,
  ): Result<String> = runCatching {
    val uid = requireUserId()
    val cleanTitle = title.trim()
    val cleanDesc = description.trim()
    require(cleanTitle.length in 3..100) { "El título debe tener entre 3 y 100 caracteres." }
    require(cleanDesc.length in 5..1000) { "La descripción debe tener entre 5 y 1000 caracteres." }

    val docRef = db.collection(COLLECTION_POSTS).document()
    val payload = buildMap<String, Any> {
      put("authorId", uid)
      put("authorName", currentDisplayName())
      put("category", category.key)
      put("animalType", animalType.key)
      put("title", cleanTitle)
      put("description", cleanDesc)
      put("status", "active")
      put("latitude", latitude.coerceIn(-90.0, 90.0))
      put("longitude", longitude.coerceIn(-180.0, 180.0))
      put("locationLabel", locationLabel.trim().take(180))
      put("manualLocation", isManualLocation)
      putAll(
        FirestoreInlineMediaStorage.postMediaCreateFields(
          mediaType = mediaType,
          mediaBase64 = mediaBase64,
          thumbnailBase64 = thumbnailBase64,
        )
      )
      put("expiresAt", PostExpirationPolicy.initialExpiryTimestamp())
      put("extensionCount", 0L)
      put("commentCount", 0L)
      put("reportCount", 0L)
      put("createdAt", FieldValue.serverTimestamp())
      put("updatedAt", FieldValue.serverTimestamp())
    }
    try {
      docRef.set(payload).await()
      docRef.id
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      throw e
    }
  }

  suspend fun updatePost(
    postId: String,
    category: PostCategory,
    animalType: AnimalType,
    title: String,
    description: String,
    status: String,
    latitude: Double,
    longitude: Double,
    locationLabel: String,
    isManualLocation: Boolean,
    mediaType: String,
    mediaBase64: String?,
    thumbnailBase64: String?,
  ): Result<Unit> = runCatching {
    requireUserId()
    val cleanTitle = title.trim()
    val cleanDesc = description.trim()
    require(cleanTitle.length in 3..100) { "El título debe tener entre 3 y 100 caracteres." }
    require(cleanDesc.length in 5..1000) { "La descripción debe tener entre 5 y 1000 caracteres." }
    require(status in listOf("active", "resolved")) { "Estado de publicación no válido." }
    require(mediaType in listOf("none", "image", "video")) { "Tipo de archivo no válido." }

    val docRef = db.collection(COLLECTION_POSTS).document(postId)
    val cleanMedia = mediaBase64?.takeIf { it.isNotEmpty() }
    val cleanThumb = thumbnailBase64?.takeIf { it.isNotEmpty() }
    val updates = buildMap<String, Any> {
      put("category", category.key)
      put("animalType", animalType.key)
      put("title", cleanTitle)
      put("description", cleanDesc)
      put("status", status)
      put("latitude", latitude.coerceIn(-90.0, 90.0))
      put("longitude", longitude.coerceIn(-180.0, 180.0))
      put("locationLabel", locationLabel.trim().take(180))
      put("manualLocation", isManualLocation)
      putAll(
        FirestoreInlineMediaStorage.postMediaUpdateFields(
          mediaType = mediaType,
          mediaBase64 = cleanMedia,
          thumbnailBase64 = cleanThumb,
        )
      )
      if (status == "active") {
        put("expiresAt", PostExpirationPolicy.initialExpiryTimestamp())
      }
      put("updatedAt", FieldValue.serverTimestamp())
    }
    try {
      docRef.update(updates).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun markPostResolved(postId: String): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection(COLLECTION_POSTS).document(postId)
    try {
      docRef.update(
        mapOf(
          "status" to "resolved",
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun extendPostExpiry(post: PetPost): Result<Long> = runCatching {
    val uid = requireUserId()
    require(post.authorId == uid) { "Solo el creador puede extender esta publicación." }
    require(post.status == "active") { "Solo puedes extender publicaciones activas." }
    val currentExpiry = PostExpirationPolicy.effectiveExpiresAtMs(
      post.expiresAt,
      post.updatedAt,
      post.createdAt,
    )
    val nextExpiryTs = PostExpirationPolicy.extendedExpiryTimestamp(currentExpiry)
    val docRef = db.collection(COLLECTION_POSTS).document(post.id)
    try {
      docRef.update(
        mapOf(
          "expiresAt" to nextExpiryTs,
          "extensionCount" to (post.extensionCount + 1L),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      nextExpiryTs.toDate().time
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun resolveAndPurgeExpiredPosts(currentUserId: String, posts: List<PetPost>): Int {
    val nowMs = System.currentTimeMillis()
    val expiredMine = posts.filter { post ->
      post.authorId == currentUserId &&
        post.id.isNotBlank() &&
        PostExpirationPolicy.evaluatePost(post, nowMs) is ExpirationState.Expired
    }
    var purgedCount = 0
    for (post in expiredMine) {
      val updates = buildMap<String, Any> {
        put("status", "resolved")
        putAll(FirestoreInlineMediaStorage.postMediaPurgeFields())
        put("updatedAt", FieldValue.serverTimestamp())
      }
      runCatching {
        db.collection(COLLECTION_POSTS).document(post.id).update(updates).await()
        purgedCount++
      }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_POSTS/${post.id}")
      }
    }
    return purgedCount
  }

  suspend fun deletePost(postId: String): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection(COLLECTION_POSTS).document(postId)
    try {
      docRef.delete().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  fun observeComments(postId: String): Flow<List<PostComment>> = flow {
    val uid = requireUserId()
    val path = "$COLLECTION_POSTS/$postId/$COLLECTION_COMMENTS"
    emitAll(
      db.collection(COLLECTION_POSTS)
        .document(postId)
        .collection(COLLECTION_COMMENTS)
        .whereIn("postStatus", listOf("active", "resolved"))
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  suspend fun addComment(postId: String, postStatus: String, text: String): Result<String> =
    runCatching {
      val uid = requireUserId()
      val cleanText = text.trim()
      require(cleanText.length in 1..500) { "El comentario debe tener entre 1 y 500 caracteres." }

      val postRef = db.collection(COLLECTION_POSTS).document(postId)
      val commentRef = postRef.collection(COLLECTION_COMMENTS).document()
      val commentPayload = mapOf(
        "postId" to postId,
        "postStatus" to postStatus,
        "authorId" to uid,
        "authorName" to currentDisplayName(),
        "text" to cleanText,
        "createdAt" to FieldValue.serverTimestamp(),
      )
      try {
        val batch = db.batch()
        batch.set(commentRef, commentPayload)
        batch.update(
          postRef,
          mapOf(
            "commentCount" to FieldValue.increment(1L),
            "lastCommentId" to commentRef.id,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        batch.commit().await()
        commentRef.id
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, commentRef.path)
        throw e
      }
    }

  fun observeMyReportedPostIds(userId: String): Flow<Set<String>> = flow {
    emitAll(
      db.collection(COLLECTION_REPORTS)
        .whereEqualTo("reporterId", userId)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(PostReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .map { it.postId }
            .toSet()
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, COLLECTION_REPORTS, userId)
          throw error
        }
    )
  }

  suspend fun reportPost(
    postId: String,
    reason: ReportReason,
    details: String?,
  ): Result<com.example.data.model.ReportOutcome> = runCatching {
    val uid = requireUserId()
    val postRef = db.collection(COLLECTION_POSTS).document(postId)
    val reportId = "post_${postId}_${uid}"
    val reportRef = db.collection(COLLECTION_REPORTS).document(reportId)
    val payload = buildMap<String, Any> {
      put("postId", postId)
      put("reporterId", uid)
      put("reason", reason.key)
      details?.trim()?.takeIf { it.isNotEmpty() }?.let { put("details", it.take(400)) }
      put("status", "pending")
      put("createdAt", FieldValue.serverTimestamp())
    }
    try {
      val newCount = db.runTransaction { transaction ->
        val existingReport = transaction.get(reportRef)
        if (existingReport.exists()) {
          throw IllegalStateException("Ya enviaste una denuncia para esta publicación.")
        }
        val postSnapshot = transaction.get(postRef)
        if (!postSnapshot.exists()) {
          throw IllegalStateException("La publicación ya no existe.")
        }
        val authorId = postSnapshot.getString("authorId").orEmpty()
        if (authorId == uid) {
          throw IllegalStateException("No puedes denunciar tu propia publicación.")
        }
        val currentCount = postSnapshot.getLong("reportCount") ?: 0L
        val nextCount = currentCount + 1L
        val updates = mutableMapOf<String, Any>(
          "reportCount" to nextCount,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (nextCount > AUTO_REVIEW_REPORT_THRESHOLD) {
          updates["status"] = "under_review"
        }
        transaction.set(reportRef, payload)
        transaction.update(postRef, updates)
        nextCount
      }.await()

      com.example.data.model.ReportOutcome(
        reportId = reportRef.id,
        newReportCount = newCount,
        movedToManualReview = newCount > AUTO_REVIEW_REPORT_THRESHOLD,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, reportRef.path)
      throw e
    }
  }

  private fun logFlowError(
    error: Throwable,
    operationType: OperationType,
    path: String,
    uid: String,
  ) {
    val firestoreError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val exceptionToLog = firestoreError ?: (error as? Exception)
    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
      handleFirestoreError(exceptionToLog, operationType, path)
    }
  }

  companion object {
    const val COLLECTION_USERS = "users"
    const val COLLECTION_PUBLIC_PROFILES = "public_profiles"
    const val COLLECTION_POSTS = "pet_posts"
    const val COLLECTION_COMMENTS = "comments"
    const val COLLECTION_REPORTS = "post_reports"
    const val AUTO_REVIEW_REPORT_THRESHOLD = 5L
  }
}
