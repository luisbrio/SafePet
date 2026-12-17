package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class PublicUserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val photoUrl: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class BlockedUser(
  @DocumentId val id: String = "",
  val blockerId: String = "",
  val blockedUserId: String = "",
  val blockedUserName: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class DirectChat(
  @DocumentId val id: String = "",
  val user1Id: String = "",
  val user1Name: String = "",
  val user1PhotoUrl: String? = null,
  val user2Id: String = "",
  val user2Name: String = "",
  val user2PhotoUrl: String? = null,
  val participantIds: List<String> = emptyList(),
  val lastMessage: String = "",
  val lastSenderId: String = "",
  val messageCount: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  @Exclude
  fun otherParticipantId(currentUserId: String): String =
    if (user1Id == currentUserId) user2Id else user1Id

  @Exclude
  fun otherParticipantName(currentUserId: String): String =
    if (user1Id == currentUserId) user2Name else user1Name

  @Exclude
  fun otherParticipantPhotoUrl(currentUserId: String): String? =
    if (user1Id == currentUserId) user2PhotoUrl else user1PhotoUrl
}

@IgnoreExtraProperties
data class DirectMessage(
  @DocumentId val id: String = "",
  val chatId: String = "",
  val senderId: String = "",
  val senderName: String = "",
  val participantIds: List<String> = emptyList(),
  val text: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

enum class UserReportReason(val key: String, val labelEs: String) {
  SPAM_ADVERTISING("spam_advertising", "Envía publicidad o spam no deseado"),
  OFFENSIVE_MESSAGES("offensive_messages", "Mensajes ofensivos, insultos o acoso"),
  SEXUAL_CONTENT("sexual_content", "Contenido o insinuaciones de índole sexual"),
  FRAUD_OR_SCAM("fraud_or_scam", "Engaño, estafa o suplantación"),
  OTHER("other", "Otro comportamiento abusivo u ofensivo");

  companion object {
    fun fromKey(key: String): UserReportReason =
      entries.firstOrNull { it.key == key } ?: OTHER
  }
}

data class UserQuickProfileTarget(
  val userId: String,
  val displayName: String,
  val photoUrl: String? = null,
  val isLoadingPhoto: Boolean = false,
)
