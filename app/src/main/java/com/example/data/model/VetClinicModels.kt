package com.example.data.model

enum class VetDataSource {
  GOOGLE_PLACES,
  OPEN_STREET_MAP,
}

data class VetClinic(
  val id: String,
  val placeId: String? = null,
  val name: String,
  val latitude: Double,
  val longitude: Double,
  val shortAddress: String = "",
  val rating: Double? = null,
  val userRatingCount: Int? = null,
  val openNow: Boolean? = null,
  val phoneNumber: String? = null,
  val websiteUri: String? = null,
  val googleMapsUri: String? = null,
  val openingHoursText: String? = null,
  val source: VetDataSource = VetDataSource.GOOGLE_PLACES,
)

data class VetGoogleReview(
  val authorName: String,
  val authorPhotoUrl: String? = null,
  val rating: Int,
  val relativeTime: String,
  val text: String,
)

data class VetClinicDetails(
  val clinic: VetClinic,
  val formattedAddress: String,
  val phoneNumber: String? = null,
  val websiteUri: String? = null,
  val googleMapsUri: String? = null,
  val rating: Double? = null,
  val userRatingCount: Int? = null,
  val openNow: Boolean? = null,
  val weekdayHours: List<String> = emptyList(),
  val editorialSummary: String? = null,
  val reviews: List<VetGoogleReview> = emptyList(),
  val reviewsStatusMessage: String? = null,
  val requiresPlacesApiKey: Boolean = false,
)
