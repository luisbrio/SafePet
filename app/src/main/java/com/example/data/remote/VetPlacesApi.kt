package com.example.data.remote

import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class PlacesLatLngDto(
  val latitude: Double,
  val longitude: Double,
)

@JsonClass(generateAdapter = true)
data class PlacesCircleDto(
  val center: PlacesLatLngDto,
  val radius: Double,
)

@JsonClass(generateAdapter = true)
data class PlacesLocationAreaDto(
  val circle: PlacesCircleDto,
)

@JsonClass(generateAdapter = true)
data class PlacesNearbySearchRequest(
  val includedTypes: List<String> = listOf("veterinary_care"),
  val maxResultCount: Int = 20,
  val languageCode: String = "es",
  val locationRestriction: PlacesLocationAreaDto,
)

@JsonClass(generateAdapter = true)
data class PlacesTextSearchRequest(
  val textQuery: String,
  val includedType: String = "veterinary_care",
  val maxResultCount: Int = 1,
  val languageCode: String = "es",
  val locationBias: PlacesLocationAreaDto,
)

@JsonClass(generateAdapter = true)
data class PlacesSearchResponse(
  val places: List<GooglePlaceDto>? = null,
)

@JsonClass(generateAdapter = true)
data class GoogleLocalizedTextDto(
  val text: String? = null,
  val languageCode: String? = null,
)

@JsonClass(generateAdapter = true)
data class GoogleOpeningHoursDto(
  val openNow: Boolean? = null,
  val weekdayDescriptions: List<String>? = null,
)

@JsonClass(generateAdapter = true)
data class GoogleAuthorAttributionDto(
  val displayName: String? = null,
  val uri: String? = null,
  val photoUri: String? = null,
)

@JsonClass(generateAdapter = true)
data class GooglePlaceReviewDto(
  val name: String? = null,
  val relativePublishTimeDescription: String? = null,
  val rating: Double? = null,
  val text: GoogleLocalizedTextDto? = null,
  val originalText: GoogleLocalizedTextDto? = null,
  val authorAttribution: GoogleAuthorAttributionDto? = null,
)

@JsonClass(generateAdapter = true)
data class GooglePlaceDto(
  val id: String? = null,
  val displayName: GoogleLocalizedTextDto? = null,
  val formattedAddress: String? = null,
  val shortFormattedAddress: String? = null,
  val location: PlacesLatLngDto? = null,
  val rating: Double? = null,
  val userRatingCount: Int? = null,
  val currentOpeningHours: GoogleOpeningHoursDto? = null,
  val nationalPhoneNumber: String? = null,
  val internationalPhoneNumber: String? = null,
  val websiteUri: String? = null,
  val googleMapsUri: String? = null,
  val businessStatus: String? = null,
  val editorialSummary: GoogleLocalizedTextDto? = null,
  val reviews: List<GooglePlaceReviewDto>? = null,
)

interface GooglePlacesApiService {
  @POST("v1/places:searchNearby")
  suspend fun searchNearby(
    @Header("X-Goog-Api-Key") apiKey: String,
    @Header("X-Goog-FieldMask") fieldMask: String,
    @Body body: PlacesNearbySearchRequest,
  ): PlacesSearchResponse

  @POST("v1/places:searchText")
  suspend fun searchText(
    @Header("X-Goog-Api-Key") apiKey: String,
    @Header("X-Goog-FieldMask") fieldMask: String,
    @Body body: PlacesTextSearchRequest,
  ): PlacesSearchResponse

  @GET("v1/places/{placeId}")
  suspend fun getPlaceDetails(
    @Path("placeId") placeId: String,
    @Query("languageCode") languageCode: String = "es",
    @Header("X-Goog-Api-Key") apiKey: String,
    @Header("X-Goog-FieldMask") fieldMask: String,
  ): GooglePlaceDto
}

@JsonClass(generateAdapter = true)
data class OverpassCenterDto(
  val lat: Double,
  val lon: Double,
)

@JsonClass(generateAdapter = true)
data class OverpassElementDto(
  val type: String? = null,
  val id: Long,
  val lat: Double? = null,
  val lon: Double? = null,
  val center: OverpassCenterDto? = null,
  val tags: Map<String, String>? = null,
)

@JsonClass(generateAdapter = true)
data class OverpassResponseDto(
  val elements: List<OverpassElementDto>? = null,
)

interface OverpassVetApiService {
  @FormUrlEncoded
  @POST("api/interpreter")
  suspend fun queryVeterinarians(
    @Field("data") query: String,
  ): OverpassResponseDto
}
