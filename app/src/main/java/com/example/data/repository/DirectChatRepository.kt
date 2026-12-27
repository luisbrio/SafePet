package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.BlockedUser
import com.example.data.model.DirectChat
import com.example.data.model.DirectMessage
import com.example.data.model.PublicUserProfile
import com.example.data.model.UserReportReason
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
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

class DirectChatRepository(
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

  private fun currentPhotoUrl(): String? {
    return auth.currentUser?.photoUrl?.toString()?.take(500)?.takeIf { it.isNotBlank() }
  }

  suspend fun fetchPublicProfile(userId: String): Result<PublicUserProfile?> = runCatching {
    requireUserId()
    val docRef = db.collection(COLLECTION_PUBLIC_PROFILES).document(userId)
    try {
      val snap = docRef.get().await()
      if (snap.exists()) {
        snap.toObject(
          PublicUserProfile::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
      } else {
        null
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, docRef.path)
      throw e
    }
  }

  fun observeBlockedUsers(userId: String): Flow<List<BlockedUser>> = flow {
    val path = "${SafePetRepository.COLLECTION_USERS}/$userId/$COLLECTION_BLOCKED_USERS"
    emitAll(
      db.collection(SafePetRepository.COLLECTION_USERS)
        .document(userId)
        .collection(COLLECTION_BLOCKED_USERS)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(BlockedUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, path, userId)
          throw error
        }
    )
  }

  suspend fun blockUser(blockedUserId: String, blockedUserName: String): Result<Unit> = runCatching {
    val uid = requireUserId()
    require(blockedUserId.isNotBlank() && blockedUserId != uid) {
      "No puedes bloquearte a ti mismo."
    }
    val safeName = blockedUserName.trim().ifBlank { "Usuario" }.take(60)
    val blockRef = db.collection(SafePetRepository.COLLECTION_USERS)
      .document(uid)
      .collection(COLLECTION_BLOCKED_USERS)
      .document(blockedUserId)

    val payload = mapOf(
      "blockerId" to uid,
      "blockedUserId" to blockedUserId,
      "blockedUserName" to safeName,
      "createdAt" to FieldValue.serverTimestamp(),
    )
    try {
      blockRef.set(payload).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, blockRef.path)
      throw e
    }
  }

  suspend fun unblockUser(blockedUserId: String): Result<Unit> = runCatching {
    val uid = requireUserId()
    val blockRef = db.collection(SafePetRepository.COLLECTION_USERS)
      .document(uid)
      .collection(COLLECTION_BLOCKED_USERS)
      .document(blockedUserId)
    try {
      blockRef.delete().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, blockRef.path)
      throw e
    }
  }

  fun observeMyDirectChats(userId: String): Flow<List<DirectChat>> = flow {
    emitAll(
      db.collection(COLLECTION_DIRECT_CHATS)
        .whereArrayContains("participantIds", userId)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(DirectChat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, COLLECTION_DIRECT_CHATS, userId)
          throw error
        }
    )
  }

  suspend fun ensureDirectChat(
    targetUserId: String,
    targetUserName: String,
    targetPhotoUrl: String? = null,
  ): Result<DirectChat> = runCatching {
    val myUid = requireUserId()
    require(targetUserId.isNotBlank() && targetUserId != myUid) {
      "No puedes iniciar un chat privado contigo mismo."
    }
    val chatId = deterministicDirectChatId(myUid, targetUserId)
    val chatRef = db.collection(COLLECTION_DIRECT_CHATS).document(chatId)
    try {
      val existing = chatRef.get().await()
      if (existing.exists()) {
        existing.toObject(DirectChat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("No se pudo abrir el chat privado.")
      } else {
        val myName = currentDisplayName()
        val myPhoto = currentPhotoUrl()
        val peerProfile = runCatching {
          db.collection(COLLECTION_PUBLIC_PROFILES).document(targetUserId).get().await()
        }.getOrNull()
        val peerProfileName = peerProfile
          ?.takeIf { it.exists() }
          ?.getString("displayName")
          ?.trim()
          ?.takeIf { it.isNotEmpty() }
          ?.take(60)
        val cleanTargetName = peerProfileName ?: targetUserName.trim().ifBlank { "Usuario" }.take(60)
        val cleanTargetPhoto = targetPhotoUrl?.take(500)?.takeIf { it.isNotBlank() }

        val myIsFirst = myUid < targetUserId
        val user1Id = if (myIsFirst) myUid else targetUserId
        val user1Name = if (myIsFirst) myName else cleanTargetName
        val user1Photo = if (myIsFirst) myPhoto else cleanTargetPhoto
        val user2Id = if (myIsFirst) targetUserId else myUid
        val user2Name = if (myIsFirst) cleanTargetName else myName
        val user2Photo = if (myIsFirst) cleanTargetPhoto else myPhoto
        val participants = listOf(user1Id, user2Id)

        val payload = buildMap<String, Any> {
          put("user1Id", user1Id)
          put("user1Name", user1Name)
          user1Photo?.let { put("user1PhotoUrl", it) }
          put("user2Id", user2Id)
          put("user2Name", user2Name)
          user2Photo?.let { put("user2PhotoUrl", it) }
          put("participantIds", participants)
          put("lastMessage", "")
          put("lastSenderId", "")
          put("messageCount", 0L)
          put("createdAt", FieldValue.serverTimestamp())
          put("updatedAt", FieldValue.serverTimestamp())
        }
        chatRef.set(payload).await()
        DirectChat(
          id = chatId,
          user1Id = user1Id,
          user1Name = user1Name,
          user1PhotoUrl = user1Photo,
          user2Id = user2Id,
          user2Name = user2Name,
          user2PhotoUrl = user2Photo,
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

  fun observeDirectMessages(chatId: String, userId: String): Flow<List<DirectMessage>> = flow {
    val path = "$COLLECTION_DIRECT_CHATS/$chatId/$COLLECTION_MESSAGES"
    emitAll(
      db.collection(COLLECTION_DIRECT_CHATS)
        .document(chatId)
        .collection(COLLECTION_MESSAGES)
        .whereArrayContains("participantIds", userId)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(DirectMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.createdAt ?: Timestamp(Long.MAX_VALUE / 1000, 0) }
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, path, userId)
          throw error
        }
    )
  }

  suspend fun sendDirectMessage(chat: DirectChat, text: String): Result<String> = runCatching {
    val uid = requireUserId()
    val cleanText = text.trim()
    require(cleanText.length in 1..1000) { "El mensaje debe tener entre 1 y 1000 caracteres." }
    require(uid in chat.participantIds && chat.participantIds.size == 2) {
      "No perteneces a este chat privado."
    }

    val chatRef = db.collection(COLLECTION_DIRECT_CHATS).document(chat.id)
    val msgRef = chatRef.collection(COLLECTION_MESSAGES).document()
    // Strictly text-only payload; no image/video fields permitted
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

  suspend fun reportUserOrMessage(
    reportedUserId: String,
    reportedUserName: String,
    reason: UserReportReason,
    details: String?,
    chatId: String? = null,
    messageId: String? = null,
    messageExcerpt: String? = null,
  ): Result<String> = runCatching {
    val uid = requireUserId()
    require(reportedUserId.isNotBlank() && reportedUserId != uid) {
      "No puedes denunciarte a ti mismo."
    }
    val reportRef = db.collection(COLLECTION_USER_REPORTS).document()
    val payload = buildMap<String, Any> {
      put("reporterId", uid)
      put("reportedUserId", reportedUserId)
      put("reportedUserName", reportedUserName.trim().ifBlank { "Usuario" }.take(60))
      chatId?.takeIf { it.isNotBlank() }?.let { put("chatId", it.take(128)) }
      messageId?.takeIf { it.isNotBlank() }?.let { put("messageId", it.take(128)) }
      messageExcerpt?.trim()?.takeIf { it.isNotEmpty() }?.let { put("messageExcerpt", it.take(300)) }
      put("reason", reason.key)
      details?.trim()?.takeIf { it.isNotEmpty() }?.let { put("details", it.take(400)) }
      put("status", "pending")
      put("createdAt", FieldValue.serverTimestamp())
    }
    try {
      reportRef.set(payload).await()
      reportRef.id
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
    const val COLLECTION_PUBLIC_PROFILES = "public_profiles"
    const val COLLECTION_BLOCKED_USERS = "blocked_users"
    const val COLLECTION_DIRECT_CHATS = "direct_chats"
    const val COLLECTION_MESSAGES = "messages"
    const val COLLECTION_USER_REPORTS = "user_reports"

    fun deterministicDirectChatId(uidA: String, uidB: String): String {
      val cleanA = uidA.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(60)
      val cleanB = uidB.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(60)
      return if (cleanA <= cleanB) "${cleanA}__${cleanB}" else "${cleanB}__${cleanA}"
    }
  }
}
