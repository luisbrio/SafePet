package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AdoptionAnimalType(val key: String, val labelEs: String) {
  DOG("dog", "Perro"),
  CAT("cat", "Gato"),
  OTHER("other", "Otro");

  companion object {
    fun fromKey(key: String): AdoptionAnimalType =
      entries.firstOrNull { it.key == key } ?: OTHER
  }
}

enum class PetSex(val key: String, val labelEs: String) {
  FEMALE("female", "Hembra"),
  MALE("male", "Macho"),
  UNKNOWN("unknown", "Sin definir");

  companion object {
    fun fromKey(key: String): PetSex =
      entries.firstOrNull { it.key == key } ?: UNKNOWN
  }
}

enum class PetAgeGroup(val key: String, val labelEs: String) {
  PUPPY("puppy", "Cachorro"),
  YOUNG("young", "Joven"),
  ADULT("adult", "Adulto"),
  SENIOR("senior", "Senior");

  companion object {
    fun fromKey(key: String): PetAgeGroup =
      entries.firstOrNull { it.key == key } ?: YOUNG
  }
}

enum class PetSize(val key: String, val labelEs: String) {
  SMALL("small", "Pequeño"),
  MEDIUM("medium", "Mediano"),
  LARGE("large", "Grande");

  companion object {
    fun fromKey(key: String): PetSize =
      entries.firstOrNull { it.key == key } ?: MEDIUM
  }
}

data class AdoptionFilterState(
  val animalType: AdoptionAnimalType? = null,
  val sex: PetSex? = null,
  val ageGroup: PetAgeGroup? = null,
  val size: PetSize? = null,
  val onlyVaccinated: Boolean = false,
  val onlySterilized: Boolean = false,
  val showAdopted: Boolean = false,
) {
  val activeSecondaryFilterCount: Int
    get() = listOf(
      sex != null,
      ageGroup != null,
      size != null,
      onlyVaccinated,
      onlySterilized,
      showAdopted,
    ).count { it }

  val activeTotalFilterCount: Int
    get() = activeSecondaryFilterCount + if (animalType != null) 1 else 0
}

@IgnoreExtraProperties
data class AdoptionPost(
  @DocumentId val id: String = "",
  val authorId: String = "",
  val authorName: String = "",
  val petName: String = "",
  val animalType: String = AdoptionAnimalType.DOG.key,
  val sex: String = PetSex.UNKNOWN.key,
  val ageGroup: String = PetAgeGroup.YOUNG.key,
  val size: String = PetSize.MEDIUM.key,
  val breed: String? = null,
  val description: String = "",
  val vaccinated: Boolean = false,
  val sterilized: Boolean = false,
  val status: String = "available",
  val latitude: Double = 0.0,
  val longitude: Double = 0.0,
  val locationLabel: String = "",
  val manualLocation: Boolean = false,
  val photoBase64: String = "",
  val photoUrl: String? = null,
  val storageProvider: String = "firestore",
  val expiresAt: Timestamp? = null,
  val mediaPurgedAt: Timestamp? = null,
  val extensionCount: Long = 0L,
  val commentCount: Long = 0L,
  val reportCount: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  @get:Exclude
  val animalKind: AdoptionAnimalType
    get() = AdoptionAnimalType.fromKey(animalType)

  @get:Exclude
  val petSex: PetSex
    get() = PetSex.fromKey(sex)

  @get:Exclude
  val petAgeGroup: PetAgeGroup
    get() = PetAgeGroup.fromKey(ageGroup)

  @get:Exclude
  val petSize: PetSize
    get() = PetSize.fromKey(size)

  @get:Exclude
  val adopted: Boolean
    get() = status == "adopted"

  @get:Exclude
  val shouldBlurMedia: Boolean
    get() = reportCount >= 1L

  @get:Exclude
  val isUnderReview: Boolean
    get() = status == "under_review"

  @get:Exclude
  val isMediaPurged: Boolean
    get() = mediaPurgedAt != null
}

@IgnoreExtraProperties
data class AdoptionReport(
  @DocumentId val id: String = "",
  val adoptionId: String = "",
  val reporterId: String = "",
  val reason: String = ReportReason.OTHER.key,
  val details: String? = null,
  val status: String = "pending",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class AdoptionComment(
  @DocumentId val id: String = "",
  val adoptionId: String = "",
  val adoptionStatus: String = "available",
  val authorId: String = "",
  val authorName: String = "",
  val text: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class AdoptionChat(
  @DocumentId val id: String = "",
  val adoptionId: String = "",
  val petName: String = "",
  val animalType: String = AdoptionAnimalType.DOG.key,
  val ownerId: String = "",
  val ownerName: String = "",
  val adopterId: String = "",
  val adopterName: String = "",
  val participantIds: List<String> = emptyList(),
  val lastMessage: String = "",
  val lastSenderId: String = "",
  val messageCount: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  @get:Exclude
  val animalKind: AdoptionAnimalType
    get() = AdoptionAnimalType.fromKey(animalType)
}

@IgnoreExtraProperties
data class AdoptionMessage(
  @DocumentId val id: String = "",
  val chatId: String = "",
  val senderId: String = "",
  val senderName: String = "",
  val participantIds: List<String> = emptyList(),
  val text: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)
