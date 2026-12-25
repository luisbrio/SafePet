package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PostCategory(val key: String, val labelEs: String) {
  LOST("lost", "Mascota perdida"),
  FOUND("found", "Mascota encontrada"),
  ABUSE("abuse", "Maltrato animal");

  companion object {
    fun fromKey(key: String): PostCategory =
      entries.firstOrNull { it.key == key } ?: LOST
  }
}

enum class AnimalType(val key: String, val labelEs: String) {
  DOG("dog", "Perro"),
  CAT("cat", "Gato"),
  BIRD("bird", "Ave"),
  OTHER("other", "Otro");

  companion object {
    fun fromKey(key: String): AnimalType =
      entries.firstOrNull { it.key == key } ?: OTHER
  }
}

enum class ReportReason(val key: String, val labelEs: String) {
  INAPPROPRIATE_CONTENT("inappropriate_content", "Contenido inapropiado u ofensivo"),
  FRAUD_OR_SCAM("fraud_or_scam", "Publicación engañosa o posible fraude"),
  FALSE_INFO("false_info", "Información falsa o broma"),
  ILLEGAL_CONTENT("illegal_content", "Contenido ilegal o peligroso"),
  WRONG_LOCATION("wrong_location", "Ubicación incorrecta"),
  SPAM("spam", "Spam o publicidad no relacionada"),
  OTHER("other", "Otro motivo");

  companion object {
    fun fromKey(key: String): ReportReason =
      entries.firstOrNull { it.key == key } ?: OTHER
  }
}

data class ReportOutcome(
  val reportId: String,
  val newReportCount: Long,
  val movedToManualReview: Boolean,
)

@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val photoUrl: String? = null,
  val neighborhood: String? = null,
  val notificationsEnabled: Boolean = true,
  val alertRadiusKm: Long = 5L,
  val lastKnownLat: Double? = null,
  val lastKnownLng: Double? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class PetPost(
  @DocumentId val id: String = "",
  val authorId: String = "",
  val authorName: String = "",
  val category: String = PostCategory.LOST.key,
  val animalType: String = AnimalType.DOG.key,
  val title: String = "",
  val description: String = "",
  val status: String = "active",
  val latitude: Double = 0.0,
  val longitude: Double = 0.0,
  val locationLabel: String = "",
  val manualLocation: Boolean = false,
  val mediaType: String = "none",
  val mediaBase64: String? = null,
  val thumbnailBase64: String? = null,
  val mediaUrl: String? = null,
  val thumbnailUrl: String? = null,
  val storageProvider: String = "firestore",
  val expiresAt: Timestamp? = null,
  val mediaPurgedAt: Timestamp? = null,
  val extensionCount: Long = 0L,
  val commentCount: Long = 0L,
  val reportCount: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  @get:com.google.firebase.firestore.Exclude
  val postCategory: PostCategory
    get() = PostCategory.fromKey(category)

  @get:com.google.firebase.firestore.Exclude
  val animalKind: AnimalType
    get() = AnimalType.fromKey(animalType)

  @get:com.google.firebase.firestore.Exclude
  val isResolved: Boolean
    get() = status == "resolved"

  @get:com.google.firebase.firestore.Exclude
  val shouldBlurMedia: Boolean
    get() = reportCount >= 1L

  @get:com.google.firebase.firestore.Exclude
  val isUnderReview: Boolean
    get() = status == "under_review"

  @get:com.google.firebase.firestore.Exclude
  val isMediaPurged: Boolean
    get() = mediaPurgedAt != null
}

@IgnoreExtraProperties
data class PostComment(
  @DocumentId val id: String = "",
  val postId: String = "",
  val postStatus: String = "active",
  val authorId: String = "",
  val authorName: String = "",
  val text: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class PostReport(
  @DocumentId val id: String = "",
  val postId: String = "",
  val reporterId: String = "",
  val reason: String = ReportReason.OTHER.key,
  val details: String? = null,
  val status: String = "pending",
  @ServerTimestamp val createdAt: Timestamp? = null,
)
