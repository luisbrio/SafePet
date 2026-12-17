package com.example.data.repository

import com.example.data.model.VetClinic
import com.example.data.model.VetDataSource
import com.example.data.remote.GoogleAuthorAttributionDto
import com.example.data.remote.GoogleLocalizedTextDto
import com.example.data.remote.GoogleOpeningHoursDto
import com.example.data.remote.GooglePlaceDto
import com.example.data.remote.GooglePlaceReviewDto
import com.example.data.remote.GooglePlacesApiService
import com.example.data.remote.OverpassCenterDto
import com.example.data.remote.OverpassElementDto
import com.example.data.remote.OverpassResponseDto
import com.example.data.remote.OverpassVetApiService
import com.example.data.remote.PlacesLatLngDto
import com.example.data.remote.PlacesNearbySearchRequest
import com.example.data.remote.PlacesSearchResponse
import com.example.data.remote.PlacesTextSearchRequest
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VetClinicRepositoryTest {

  private class FakePlacesApi(
    var nearbyPlaces: List<GooglePlaceDto> = emptyList(),
    var detailsDto: GooglePlaceDto? = null,
    var searchTextPlaces: List<GooglePlaceDto> = emptyList(),
  ) : GooglePlacesApiService {
    override suspend fun searchNearby(
      apiKey: String,
      fieldMask: String,
      body: PlacesNearbySearchRequest,
    ): PlacesSearchResponse = PlacesSearchResponse(places = nearbyPlaces)

    override suspend fun searchText(
      apiKey: String,
      fieldMask: String,
      body: PlacesTextSearchRequest,
    ): PlacesSearchResponse = PlacesSearchResponse(places = searchTextPlaces)

    override suspend fun getPlaceDetails(
      placeId: String,
      languageCode: String,
      apiKey: String,
      fieldMask: String,
    ): GooglePlaceDto = requireNotNull(detailsDto) { "No details mocked" }
  }

  private class FakeOverpassApi(
    var elements: List<OverpassElementDto> = emptyList(),
  ) : OverpassVetApiService {
    override suspend fun queryVeterinarians(query: String): OverpassResponseDto =
      OverpassResponseDto(elements = elements)
  }

  @Test
  fun fetchNearbyVetClinics_usesGooglePlaces_whenApiKeyConfigured() = runTest {
    val placesApi = FakePlacesApi(
      nearbyPlaces = listOf(
        GooglePlaceDto(
          id = "place_vet_1",
          displayName = GoogleLocalizedTextDto("Clínica Vet Patitas", "es"),
          shortFormattedAddress = "Av. Providencia 1234",
          location = PlacesLatLngDto(-33.43, -70.62),
          rating = 4.8,
          userRatingCount = 95,
          currentOpeningHours = GoogleOpeningHoursDto(openNow = true),
        )
      )
    )
    val repo = VetClinicRepository(
      placesApi = placesApi,
      overpassApi = FakeOverpassApi(),
      apiKeyProvider = { "real-test-key" },
    )

    val result = repo.fetchNearbyVetClinics(-33.43, -70.62)
    assertTrue(result.isSuccess)
    val clinics = result.getOrThrow()
    assertEquals(1, clinics.size)
    assertEquals("Clínica Vet Patitas", clinics.first().name)
    assertEquals(VetDataSource.GOOGLE_PLACES, clinics.first().source)
    assertEquals(4.8, clinics.first().rating ?: 0.0, 0.01)
  }

  @Test
  fun fetchNearbyVetClinics_fallsBackToOverpass_whenPlaceholderApiKey() = runTest {
    val overpassApi = FakeOverpassApi(
      elements = listOf(
        OverpassElementDto(
          type = "way",
          id = 42L,
          center = OverpassCenterDto(-33.44, -70.65),
          tags = mapOf(
            "name" to "Veterinaria San Roque",
            "addr:street" to "Alameda",
            "addr:housenumber" to "555",
            "addr:city" to "Santiago",
            "phone" to "+56 2 2345 6789",
          ),
        )
      )
    )
    val repo = VetClinicRepository(
      placesApi = FakePlacesApi(),
      overpassApi = overpassApi,
      apiKeyProvider = { "MY_PLACES_API_KEY" },
    )

    val result = repo.fetchNearbyVetClinics(-33.44, -70.65)
    assertTrue(result.isSuccess)
    val clinics = result.getOrThrow()
    assertEquals(1, clinics.size)
    assertEquals("Veterinaria San Roque", clinics.first().name)
    assertEquals("Alameda 555, Santiago", clinics.first().shortAddress)
    assertEquals(VetDataSource.OPEN_STREET_MAP, clinics.first().source)
  }

  @Test
  fun getVetClinicDetails_returnsGoogleReviewsAndDetails_whenApiKeyConfigured() = runTest {
    val placesApi = FakePlacesApi(
      detailsDto = GooglePlaceDto(
        id = "place_vet_1",
        displayName = GoogleLocalizedTextDto("Clínica Vet Patitas", "es"),
        formattedAddress = "Av. Providencia 1234, Providencia, Chile",
        nationalPhoneNumber = "+56 2 2222 3333",
        websiteUri = "https://vetpatitas.example.cl",
        googleMapsUri = "https://maps.google.com/?cid=123",
        rating = 4.9,
        userRatingCount = 210,
        currentOpeningHours = GoogleOpeningHoursDto(
          openNow = true,
          weekdayDescriptions = listOf("lunes: 09:00–20:00"),
        ),
        reviews = listOf(
          GooglePlaceReviewDto(
            rating = 5.0,
            relativePublishTimeDescription = "hace 1 semana",
            text = GoogleLocalizedTextDto("Excelente atención con mi gatito.", "es"),
            authorAttribution = GoogleAuthorAttributionDto(
              displayName = "Carolina M.",
              photoUri = "//lh3.googleusercontent.com/avatar.jpg",
            ),
          )
        ),
      )
    )
    val repo = VetClinicRepository(
      placesApi = placesApi,
      overpassApi = FakeOverpassApi(),
      apiKeyProvider = { "real-test-key" },
    )
    val clinic = VetClinic(
      id = "gp_place_vet_1",
      placeId = "place_vet_1",
      name = "Clínica Vet Patitas",
      latitude = -33.43,
      longitude = -70.62,
    )

    val result = repo.getVetClinicDetails(clinic)
    assertTrue(result.isSuccess)
    val details = result.getOrThrow()
    assertFalse(details.requiresPlacesApiKey)
    assertEquals("Av. Providencia 1234, Providencia, Chile", details.formattedAddress)
    assertEquals(1, details.reviews.size)
    assertEquals("Carolina M.", details.reviews.first().authorName)
    assertEquals("https://lh3.googleusercontent.com/avatar.jpg", details.reviews.first().authorPhotoUrl)
    assertEquals("Excelente atención con mi gatito.", details.reviews.first().text)
  }
}
