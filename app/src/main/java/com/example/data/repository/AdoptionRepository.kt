package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AdoptionAnimalType
import com.example.data.model.AdoptionChat
import com.example.data.model.AdoptionComment
import com.example.data.model.AdoptionMessage
import com.example.data.model.AdoptionPost
import com.example.data.model.AdoptionReport
import com.example.data.model.PetAgeGroup
import com.example.data.model.PetSex
import com.example.data.model.PetSize
import com.example.data.model.ReportOutcome
import com.example.data.model.ReportReason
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

class AdoptionRepository(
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
      ?: throw IllegalStateException("Debes iniciar sesión para continuar.")
  }

  private fun currentDisplayName(): String {
    val raw = auth.currentUser?.displayName?.trim()
    return if (!raw.isNullOrBlank()) raw.take(60) else "Amante Animal"
  }

  fun observeAdoptions(): Flow<List<AdoptionPost>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection(COLLECTION_ADOPTIONS)
        .whereIn("status", listOf("available", "adopted"))
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(AdoptionPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, COLLECTION_ADOPTIONS, uid)
          throw error
        }
    )
  }

  suspend fun fetchAdoptionsOnce(): Result<List<AdoptionPost>> = runCatching {
    requireUserId()
    try {
      db.collection(COLLECTION_ADOPTIONS)
        .whereIn("status", listOf("available", "adopted"))
        .get()
        .await()
        .toObjects(AdoptionPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, COLLECTION_ADOPTIONS)
      throw e
    }
  }

  suspend fun createAdoption(
    petName: String,
    animalType: AdoptionAnimalType,
    sex: PetSex,
    ageGroup: PetAgeGroup,
    size: PetSize,
    breed: String?,
    description: String,
    vaccinated: Boolean,
    sterilized: Boolean,
    latitude: Double,
    longitude: Double,
    locationLabel: String,
    isManualLocation: Boolean,
    photoBase64: String,
  ): Result<String> = runCatching {
    val uid = requireUserId()
    val cleanName = petName.trim()
    val cleanDesc = description.trim()
    val cleanBreed = breed?.trim()?.takeIf { it.isNotEmpty() }?.take(60)
    require(cleanName.length in 2..60) { "El nombre de la mascota debe tener entre 2 y 60 caracteres." }
    require(cleanDesc.length in 5..1000) { "La descripción debe tener entre 5 y 1000 caracteres." }
    require(photoBase64.isNotEmpty() && photoBase64.length <= 750_000) {
      "Debes adjuntar una foto válida de la mascota en adopción."
    }

    val docRef = db.collection(COLLECTION_ADOPTIONS).document()
    val payload = buildMap<String, Any> {
      put("authorId", uid)
      put("authorName", currentDisplayName())
      put("petName", cleanName)
      put("animalType", animalType.key)
      put("sex", sex.key)
      put("ageGroup", ageGroup.key)
      put("size", size.key)
      cleanBreed?.let { put("breed", it) }
      put("description", cleanDesc)
      put("vaccinated", vaccinated)
      put("sterilized", sterilized)
      put("status", "available")
      put("latitude", latitude.coerceIn(-90.0, 90.0))
      put("longitude", longitude.coerceIn(-180.0, 180.0))
      put("locationLabel", locationLabel.trim().take(180))
      put("manualLocation", isManualLocation)
      putAll(FirestoreInlineMediaStorage.adoptionPhotoCreateFields(photoBase64 = photoBase64))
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

  suspend fun updateAdoption(
    adoptionId: String,
    petName: String,
    animalType: AdoptionAnimalType,
    sex: PetSex,
    ageGroup: PetAgeGroup,
    size: PetSize,
    breed: String?,
    description: String,
    vaccinated: Boolean,
    sterilized: Boolean,
    status: String,
    latitude: Double,
    longitude: Double,
    locationLabel: String,
    isManualLocation: Boolean,
    photoBase64: String,
  ): Result<Unit> = runCatching {
    requireUserId()
    val cleanName = petName.trim()
    val cleanDesc = description.trim()
    val cleanBreed = breed?.trim()?.takeIf { it.isNotEmpty() }?.take(60)
    require(cleanName.length in 2..60) { "El nombre de la mascota debe tener entre 2 y 60 caracteres." }
    require(cleanDesc.length in 5..1000) { "La descripción debe tener entre 5 y 1000 caracteres." }
    require(photoBase64.isNotEmpty() && photoBase64.length <= 750_000) {
      "Debes adjuntar una foto válida de la mascota en adopción."
    }
    require(status in listOf("available", "adopted")) { "Estado de adopción no válido." }

    val docRef = db.collection(COLLECTION_ADOPTIONS).document(adoptionId)
    val updates = buildMap<String, Any> {
      put("petName", cleanName)
      put("animalType", animalType.key)
      put("sex", sex.key)
      put("ageGroup", ageGroup.key)
      put("size", size.key)
      put("breed", cleanBreed ?: FieldValue.delete())
      put("description", cleanDesc)
      put("vaccinated", vaccinated)
      put("sterilized", sterilized)
      put("status", status)
      put("latitude", latitude.coerceIn(-90.0, 90.0))
      put("longitude", longitude.coerceIn(-180.0, 180.0))
      put("locationLabel", locationLabel.trim().take(180))
      put("manualLocation", isManualLocation)
      put("photoBase64", photoBase64)
      if (status == "available") {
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

  suspend fun markAsAdopted(adoptionId: String): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection(COLLECTION_ADOPTIONS).document(adoptionId)
    try {
      docRef.update(
        mapOf(
          "status" to "adopted",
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

  suspend fun extendAdoptionExpiry(adoption: AdoptionPost): Result<Long> = runCatching {
    val uid = requireUserId()
    require(adoption.authorId == uid) { "Solo el creador puede extender esta publicación." }
    require(adoption.status == "available") { "Solo puedes extender adopciones disponibles." }
    val currentExpiry = PostExpirationPolicy.effectiveExpiresAtMs(
      adoption.expiresAt,
      adoption.updatedAt,
      adoption.createdAt,
    )
    val nextExpiryTs = PostExpirationPolicy.extendedExpiryTimestamp(currentExpiry)
    val docRef = db.collection(COLLECTION_ADOPTIONS).document(adoption.id)
    try {
      docRef.update(
        mapOf(
          "expiresAt" to nextExpiryTs,
          "extensionCount" to (adoption.extensionCount + 1L),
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

  suspend fun closeAndPurgeExpiredAdoptions(
    currentUserId: String,
    adoptions: List<AdoptionPost>,
  ): Int {
    val nowMs = System.currentTimeMillis()
    val expiredMine = adoptions.filter { adoption ->
      adoption.authorId == currentUserId &&
        adoption.id.isNotBlank() &&
        PostExpirationPolicy.evaluateAdoption(adoption, nowMs) is ExpirationState.Expired
    }
    var purgedCount = 0
    for (adoption in expiredMine) {
      val updates = buildMap<String, Any> {
        put("status", "adopted")
        putAll(FirestoreInlineMediaStorage.adoptionPhotoPurgeFields())
        put("updatedAt", FieldValue.serverTimestamp())
      }
      runCatching {
        db.collection(COLLECTION_ADOPTIONS).document(adoption.id).update(updates).await()
        purgedCount++
      }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_ADOPTIONS/${adoption.id}")
      }
    }
    return purgedCount
  }

  suspend fun deleteAdoption(adoptionId: String): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection(COLLECTION_ADOPTIONS).document(adoptionId)
    try {
      docRef.delete().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  fun observeMyReportedAdoptionIds(userId: String): Flow<Set<String>> = flow {
    emitAll(
      db.collection(COLLECTION_ADOPTION_REPORTS)
        .whereEqualTo("reporterId", userId)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(AdoptionReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .map { it.adoptionId }
            .toSet()
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, COLLECTION_ADOPTION_REPORTS, userId)
          throw error
        }
    )
  }

  suspend fun reportAdoption(
    adoptionId: String,
    reason: ReportReason,
    details: String?,
  ): Result<ReportOutcome> = runCatching {
    val uid = requireUserId()
    val adoptionRef = db.collection(COLLECTION_ADOPTIONS).document(adoptionId)
    val reportId = "adopt_${adoptionId}_${uid}"
    val reportRef = db.collection(COLLECTION_ADOPTION_REPORTS).document(reportId)
    val payload = buildMap<String, Any> {
      put("adoptionId", adoptionId)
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
        val adoptionSnap = transaction.get(adoptionRef)
        if (!adoptionSnap.exists()) {
          throw IllegalStateException("La publicación ya no existe.")
        }
        val authorId = adoptionSnap.getString("authorId").orEmpty()
        if (authorId == uid) {
          throw IllegalStateException("No puedes denunciar tu propia publicación.")
        }
        val currentCount = adoptionSnap.getLong("reportCount") ?: 0L
        val nextCount = currentCount + 1L
        val updates = mutableMapOf<String, Any>(
          "reportCount" to nextCount,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (nextCount > SafePetRepository.AUTO_REVIEW_REPORT_THRESHOLD) {
          updates["status"] = "under_review"
        }
        transaction.set(reportRef, payload)
        transaction.update(adoptionRef, updates)
        nextCount
      }.await()

      ReportOutcome(
        reportId = reportRef.id,
        newReportCount = newCount,
        movedToManualReview = newCount > SafePetRepository.AUTO_REVIEW_REPORT_THRESHOLD,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, reportRef.path)
      throw e
    }
  }

  fun observeAdoptionComments(adoptionId: String): Flow<List<AdoptionComment>> = flow {
    val uid = requireUserId()
    val path = "$COLLECTION_ADOPTIONS/$adoptionId/$COLLECTION_COMMENTS"
    emitAll(
      db.collection(COLLECTION_ADOPTIONS)
        .document(adoptionId)
        .collection(COLLECTION_COMMENTS)
        .whereIn("adoptionStatus", listOf("available", "adopted"))
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(AdoptionComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  suspend fun addAdoptionComment(
    adoptionId: String,
    adoptionStatus: String,
    text: String,
  ): Result<String> = runCatching {
    val uid = requireUserId()
    val cleanText = text.trim()
    require(cleanText.length in 1..500) { "El comentario debe tener entre 1 y 500 caracteres." }

    val adoptionRef = db.collection(COLLECTION_ADOPTIONS).document(adoptionId)
    val commentRef = adoptionRef.collection(COLLECTION_COMMENTS).document()
    val commentPayload = mapOf(
      "adoptionId" to adoptionId,
      "adoptionStatus" to adoptionStatus,
      "authorId" to uid,
      "authorName" to currentDisplayName(),
      "text" to cleanText,
      "createdAt" to FieldValue.serverTimestamp(),
    )
    try {
      val batch = db.batch()
      batch.set(commentRef, commentPayload)
      batch.update(
        adoptionRef,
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

  fun observeMyAdoptionChats(userId: String): Flow<List<AdoptionChat>> = flow {
    emitAll(
      db.collection(COLLECTION_ADOPTION_CHATS)
        .whereArrayContains("participantIds", userId)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(AdoptionChat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, COLLECTION_ADOPTION_CHATS, userId)
          throw error
        }
    )
  }

  suspend fun ensureAdoptionChat(adoption: AdoptionPost): Result<AdoptionChat> = runCatching {
    val adopterUid = requireUserId()
    require(adoption.authorId != adopterUid) {
      "No puedes enviarte mensajes privados en tu propia publicación."
    }
    val chatId = deterministicChatId(adoption.id, adopterUid)
    val chatRef = db.collection(COLLECTION_ADOPTION_CHATS).document(chatId)
    try {
      val existing = chatRef.get().await()
      if (existing.exists()) {
        existing.toObject(AdoptionChat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("No se pudo abrir la conversación.")
      } else {
        val adopterName = currentDisplayName()
        val participants = listOf(adoption.authorId, adopterUid)
        val payload = mapOf(
          "adoptionId" to adoption.id,
          "petName" to adoption.petName.take(60),
          "animalType" to adoption.animalKind.key,
          "ownerId" to adoption.authorId,
          "ownerName" to adoption.authorName.ifBlank { "Publicador" }.take(60),
          "adopterId" to adopterUid,
          "adopterName" to adopterName,
          "participantIds" to participants,
          "lastMessage" to "",
          "lastSenderId" to "",
          "messageCount" to 0L,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        chatRef.set(payload).await()
        AdoptionChat(
          id = chatId,
          adoptionId = adoption.id,
          petName = adoption.petName.take(60),
          animalType = adoption.animalKind.key,
          ownerId = adoption.authorId,
          ownerName = adoption.authorName.ifBlank { "Publicador" }.take(60),
          adopterId = adopterUid,
          adopterName = adopterName,
          participantIds = participants,
          lastMessage = "",
          lastSenderId = "",
          messageCount = 0L,
        )
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: FirebaseFirestoreException) {
      handleFirestoreError(e, OperationType.WRITE, chatRef.path)
      if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
        throw IllegalStateException("No es posible abrir este chat porque uno de los usuarios bloqueó al otro.")
      }
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, chatRef.path)
      throw e
    }
  }

  fun observeChatMessages(chatId: String, userId: String): Flow<List<AdoptionMessage>> = flow {
    val path = "$COLLECTION_ADOPTION_CHATS/$chatId/$COLLECTION_MESSAGES"
    emitAll(
      db.collection(COLLECTION_ADOPTION_CHATS)
        .document(chatId)
        .collection(COLLECTION_MESSAGES)
        .whereArrayContains("participantIds", userId)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(AdoptionMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.createdAt ?: Timestamp(Long.MAX_VALUE / 1000, 0) }
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, path, userId)
          throw error
        }
    )
  }

  suspend fun sendChatMessage(chat: AdoptionChat, text: String): Result<String> = runCatching {
    val uid = requireUserId()
    val cleanText = text.trim()
    require(cleanText.length in 1..1000) { "El mensaje debe tener entre 1 y 1000 caracteres." }
    require(uid in chat.participantIds && chat.participantIds.size == 2) {
      "No perteneces a esta conversación privada."
    }

    val chatRef = db.collection(COLLECTION_ADOPTION_CHATS).document(chat.id)
    val msgRef = chatRef.collection(COLLECTION_MESSAGES).document()
    val messagePayload = mapOf(
      "chatId" to chat.id,
      "senderId" to uid,
      "senderName" to currentDisplayName(),
      "participantIds" to chat.participantIds,
      "text" to cleanText,
      "createdAt" to FieldValue.serverTimestamp(),
    )
    try {
      val batch = db.batch()
      batch.set(msgRef, messagePayload)
      batch.update(
        chatRef,
        mapOf(
          "lastMessage" to cleanText.take(500),
          "lastSenderId" to uid,
          "messageCount" to FieldValue.increment(1L),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      msgRef.id
    } catch (e: CancellationException) {
      throw e
    } catch (e: FirebaseFirestoreException) {
      handleFirestoreError(e, OperationType.CREATE, msgRef.path)
      if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
        throw IllegalStateException("No se pudo enviar el mensaje porque la conversación está bloqueada.")
      }
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, msgRef.path)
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
    const val COLLECTION_ADOPTIONS = "adoptions"
    const val COLLECTION_COMMENTS = "comments"
    const val COLLECTION_ADOPTION_CHATS = "adoption_chats"
    const val COLLECTION_MESSAGES = "messages"
    const val COLLECTION_ADOPTION_REPORTS = "adoption_reports"

    fun deterministicChatId(adoptionId: String, adopterUid: String): String {
      val safeAdoption = adoptionId.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(60)
      val safeAdopter = adopterUid.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(60)
      return "${safeAdoption}_${safeAdopter}"
    }
  }
}
