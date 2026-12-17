package com.example.data.repository

import android.net.Uri
import android.util.Log
import com.example.BuildConfig
import com.example.data.model.VetClinic
import com.example.data.model.VetClinicDetails
import com.example.data.model.VetDataSource
import com.example.data.model.VetGoogleReview
import com.example.data.remote.GooglePlaceDto
import com.example.data.remote.GooglePlacesApiService
import com.example.data.remote.OverpassElementDto
import com.example.data.remote.OverpassVetApiService
import com.example.data.remote.PlacesCircleDto
import com.example.data.remote.PlacesLatLngDto
import com.example.data.remote.PlacesLocationAreaDto
import com.example.data.remote.PlacesNearbySearchRequest
import com.example.data.remote.PlacesTextSearchRequest
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class VetClinicRepository(
  private val placesApi: GooglePlacesApiService = defaultPlacesApi(),
  private val overpassApi: OverpassVetApiService = defaultOverpassApi(),
  private val apiKeyProvider: () -> String = { BuildConfig.PLACES_API_KEY },
) {
  private val detailsCache = ConcurrentHashMap<String, VetClinicDetails>()

  private fun configuredApiKey(): String? {
    val raw = apiKeyProvider().trim()
    return raw.takeIf { it.isNotBlank() && it != PLACEHOLDER_KEY }
  }

  suspend fun fetchNearbyVetClinics(
    latitude: Double,
    longitude: Double,
    radiusMeters: Double = 5000.0,
  ): Result<List<VetClinic>> = withContext(Dispatchers.IO) {
    val apiKey = configuredApiKey()
    if (apiKey != null) {
      val googleResult = runCatchingCancellable {
        val response = placesApi.searchNearby(
          apiKey = apiKey,
          fieldMask = NEARBY_FIELD_MASK,
          body = PlacesNearbySearchRequest(
            includedTypes = listOf("veterinary_care"),
            maxResultCount = 20,
            languageCode = "es",
            locationRestriction = PlacesLocationAreaDto(
              circle = PlacesCircleDto(
                center = PlacesLatLngDto(latitude, longitude),
                radius = radiusMeters.coerceIn(500.0, 25000.0),
              )
            ),
          ),
        )
        response.places.orEmpty().mapNotNull { it.toVetClinic() }
      }
      googleResult.onFailure { err ->
        Log.w(TAG, "Google Places nearby search failed, falling back to Overpass: ${err.message}")
      }
      val places = googleResult.getOrNull()
      if (!places.isNullOrEmpty()) {
        return@withContext Result.success(places)
      }
    }

    // Fallback to real OpenStreetMap veterinary clinics so pins still load before PLACES_API_KEY is set
    return@withContext runCatchingCancellable {
      val radiusInt = radiusMeters.toInt().coerceIn(1000, 15000)
      val query = String.format(
        Locale.US,
        "[out:json][timeout:12];(node[\"amenity\"=\"veterinary\"](around:%d,%.6f,%.6f);way[\"amenity\"=\"veterinary\"](around:%d,%.6f,%.6f););out center 25;",
        radiusInt,
        latitude,
        longitude,
        radiusInt,
        latitude,
        longitude,
      )
      val response = overpassApi.queryVeterinarians(query)
      response.elements.orEmpty().mapNotNull { it.toVetClinic() }
    }
  }

  suspend fun getVetClinicDetails(clinic: VetClinic): Result<VetClinicDetails> =
    withContext(Dispatchers.IO) {
      detailsCache[clinic.id]?.let { cached ->
        return@withContext Result.success(cached)
      }

      val apiKey = configuredApiKey()
      if (apiKey == null) {
        val fallbackUri = clinic.googleMapsUri ?: buildGoogleMapsSearchUrl(clinic)
        val details = VetClinicDetails(
          clinic = clinic,
          formattedAddress = clinic.shortAddress.ifBlank {
            String.format(Locale.US, "%.5f, %.5f", clinic.latitude, clinic.longitude)
          },
          phoneNumber = clinic.phoneNumber,
          websiteUri = clinic.websiteUri,
          googleMapsUri = fallbackUri,
          rating = clinic.rating,
          userRatingCount = clinic.userRatingCount,
          openNow = clinic.openNow,
          weekdayHours = clinic.openingHoursText?.let { listOf(it) }.orEmpty(),
          reviews = emptyList(),
          reviewsStatusMessage =
            "Para ver las reseñas de Google aquí, agrega PLACES_API_KEY en el panel Secrets de AI Studio. También puedes abrirlas en Google Maps.",
          requiresPlacesApiKey = true,
        )
        return@withContext Result.success(details)
      }

      runCatchingCancellable {
        val resolvedPlaceId = clinic.placeId ?: resolveGooglePlaceId(clinic, apiKey)
        if (resolvedPlaceId == null) {
          return@runCatchingCancellable VetClinicDetails(
            clinic = clinic,
            formattedAddress = clinic.shortAddress.ifBlank {
              String.format(Locale.US, "%.5f, %.5f", clinic.latitude, clinic.longitude)
            },
            phoneNumber = clinic.phoneNumber,
            websiteUri = clinic.websiteUri,
            googleMapsUri = clinic.googleMapsUri ?: buildGoogleMapsSearchUrl(clinic),
            rating = clinic.rating,
            userRatingCount = clinic.userRatingCount,
            openNow = clinic.openNow,
            weekdayHours = clinic.openingHoursText?.let { listOf(it) }.orEmpty(),
            reviews = emptyList(),
            reviewsStatusMessage = "No encontramos ficha verificada en Google Places para esta clínica.",
          )
        }

        val dto = placesApi.getPlaceDetails(
          placeId = resolvedPlaceId,
          languageCode = "es",
          apiKey = apiKey,
          fieldMask = DETAILS_FIELD_MASK,
        )
        val updatedClinic = dto.toVetClinic() ?: clinic.copy(placeId = resolvedPlaceId)
        val reviews = dto.reviews.orEmpty().mapNotNull { rev ->
          val author = rev.authorAttribution?.displayName?.trim().orEmpty()
          val commentText = rev.text?.text?.trim()?.takeIf { it.isNotEmpty() }
            ?: rev.originalText?.text?.trim().orEmpty()
          if (author.isBlank() && commentText.isBlank()) return@mapNotNull null
          VetGoogleReview(
            authorName = author.ifBlank { "Usuario de Google" },
            authorPhotoUrl = rev.authorAttribution?.photoUri?.let { normalizeUrl(it) },
            rating = (rev.rating ?: 5.0).toInt().coerceIn(1, 5),
            relativeTime = rev.relativePublishTimeDescription?.trim().orEmpty(),
            text = commentText,
          )
        }

        val details = VetClinicDetails(
          clinic = updatedClinic,
          formattedAddress = dto.formattedAddress?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: dto.shortFormattedAddress?.trim()
            ?: clinic.shortAddress.ifBlank {
              String.format(Locale.US, "%.5f, %.5f", clinic.latitude, clinic.longitude)
            },
          phoneNumber = dto.nationalPhoneNumber?.trim()?.takeIf { it.isNotEmpty() }
            ?: dto.internationalPhoneNumber?.trim()
            ?: clinic.phoneNumber,
          websiteUri = dto.websiteUri ?: clinic.websiteUri,
          googleMapsUri = dto.googleMapsUri ?: clinic.googleMapsUri ?: buildGoogleMapsSearchUrl(updatedClinic),
          rating = dto.rating ?: clinic.rating,
          userRatingCount = dto.userRatingCount ?: clinic.userRatingCount,
          openNow = dto.currentOpeningHours?.openNow ?: clinic.openNow,
          weekdayHours = dto.currentOpeningHours?.weekdayDescriptions.orEmpty(),
          editorialSummary = dto.editorialSummary?.text?.trim()?.takeIf { it.isNotEmpty() },
          reviews = reviews,
          reviewsStatusMessage = if (reviews.isEmpty()) {
            "Esta clínica aún no tiene reseñas escritas en Google."
          } else {
            null
          },
          requiresPlacesApiKey = false,
        )
        detailsCache[clinic.id] = details
        details
      }
    }

  private suspend fun resolveGooglePlaceId(clinic: VetClinic, apiKey: String): String? {
    return runCatchingCancellable {
      val response = placesApi.searchText(
        apiKey = apiKey,
        fieldMask = "places.id,places.displayName,places.location",
        body = PlacesTextSearchRequest(
          textQuery = "${clinic.name} veterinaria",
          includedType = "veterinary_care",
          maxResultCount = 1,
          languageCode = "es",
          locationBias = PlacesLocationAreaDto(
            circle = PlacesCircleDto(
              center = PlacesLatLngDto(clinic.latitude, clinic.longitude),
              radius = 1200.0,
            )
          ),
        ),
      )
      response.places.orEmpty().firstOrNull()?.id
    }.getOrNull()
  }

  private fun GooglePlaceDto.toVetClinic(): VetClinic? {
    val placeId = id?.takeIf { it.isNotBlank() } ?: return null
    val loc = location ?: return null
    val title = displayName?.text?.trim()?.takeIf { it.isNotEmpty() } ?: "Clínica Veterinaria"
    return VetClinic(
      id = "gp_$placeId",
      placeId = placeId,
      name = title,
      latitude = loc.latitude,
      longitude = loc.longitude,
      shortAddress = shortFormattedAddress?.trim()?.takeIf { it.isNotEmpty() }
        ?: formattedAddress?.trim().orEmpty(),
      rating = rating,
      userRatingCount = userRatingCount,
      openNow = currentOpeningHours?.openNow,
      phoneNumber = nationalPhoneNumber ?: internationalPhoneNumber,
      websiteUri = websiteUri,
      googleMapsUri = googleMapsUri,
      source = VetDataSource.GOOGLE_PLACES,
    )
  }

  private fun OverpassElementDto.toVetClinic(): VetClinic? {
    val resolvedLat = lat ?: center?.lat ?: return null
    val resolvedLng = lon ?: center?.lon ?: return null
    val tagMap = tags.orEmpty()
    val name = tagMap["name"]?.trim()?.takeIf { it.isNotEmpty() } ?: "Clínica Veterinaria"
    val street = tagMap["addr:street"]?.trim().orEmpty()
    val number = tagMap["addr:housenumber"]?.trim().orEmpty()
    val streetLine = listOf(street, number).filter { it.isNotEmpty() }.joinToString(" ")
    val locality = tagMap["addr:suburb"] ?: tagMap["addr:city"]
    val address = listOfNotNull(
      streetLine.takeIf { it.isNotEmpty() },
      locality?.trim()?.takeIf { it.isNotEmpty() },
    ).joinToString(", ")

    val phone = tagMap["phone"] ?: tagMap["contact:phone"]
    val website = tagMap["website"] ?: tagMap["contact:website"]
    val hours = tagMap["opening_hours"]

    return VetClinic(
      id = "osm_${type ?: "node"}_$id",
      placeId = null,
      name = name,
      latitude = resolvedLat,
      longitude = resolvedLng,
      shortAddress = address,
      phoneNumber = phone,
      websiteUri = website,
      openingHoursText = hours,
      source = VetDataSource.OPEN_STREET_MAP,
    )
  }

  private fun buildGoogleMapsSearchUrl(clinic: VetClinic): String {
    val query = Uri.encode("${clinic.name} ${clinic.shortAddress}".trim())
    return "https://www.google.com/maps/search/?api=1&query=$query"
  }

  private fun normalizeUrl(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
  }

  private suspend inline fun <T> runCatchingCancellable(block: () -> T): Result<T> {
    return try {
      Result.success(block())
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  companion object {
    private const val TAG = "VetClinicRepository"
    private const val PLACEHOLDER_KEY = "MY_PLACES_API_KEY"
    private const val NEARBY_FIELD_MASK =
      "places.id,places.displayName,places.formattedAddress,places.shortFormattedAddress," +
        "places.location,places.rating,places.userRatingCount,places.currentOpeningHours.openNow," +
        "places.googleMapsUri"
    private const val DETAILS_FIELD_MASK =
      "id,displayName,formattedAddress,shortFormattedAddress,location,nationalPhoneNumber," +
        "internationalPhoneNumber,websiteUri,googleMapsUri,rating,userRatingCount," +
        "currentOpeningHours.openNow,currentOpeningHours.weekdayDescriptions," +
        "businessStatus,editorialSummary,reviews"

    private val sharedClient: OkHttpClient by lazy {
      OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    }

    private val sharedMoshi: Moshi by lazy {
      Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    }

    fun defaultPlacesApi(): GooglePlacesApiService =
      Retrofit.Builder()
        .baseUrl("https://places.googleapis.com/")
        .client(sharedClient)
        .addConverterFactory(MoshiConverterFactory.create(sharedMoshi))
        .build()
        .create(GooglePlacesApiService::class.java)

    fun defaultOverpassApi(): OverpassVetApiService =
      Retrofit.Builder()
        .baseUrl("https://overpass-api.de/")
        .client(sharedClient)
        .addConverterFactory(MoshiConverterFactory.create(sharedMoshi))
        .build()
        .create(OverpassVetApiService::class.java)
  }
}
