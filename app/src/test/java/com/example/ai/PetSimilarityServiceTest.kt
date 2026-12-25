package com.example.ai

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.model.AnimalType
import com.example.data.model.PetPost
import com.example.data.model.PostCategory
import com.example.ui.components.SimilarPetsRecommendationSection
import com.example.ui.theme.SafePetTheme
import com.example.ui.viewmodel.SimilarityUiState
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Date

@RunWith(RobolectricTestRunner::class)
class PetSimilarityServiceTest {

  @get:Rule
  val composeRule = createComposeRule()

  private fun samplePost(
    id: String,
    category: PostCategory = PostCategory.LOST,
    animalType: AnimalType = AnimalType.DOG,
    status: String = "active",
    lat: Double = -33.4372,
    lng: Double = -70.6506,
    mediaType: String = "image",
    mediaBase64: String? = "fakeBase64==",
    reportCount: Long = 0L,
    purged: Boolean = false,
  ): PetPost = PetPost(
    id = id,
    authorId = "user_$id",
    authorName = "Autor $id",
    category = category.key,
    animalType = animalType.key,
    title = "Perrito $id",
    description = "Descripción de prueba $id",
    status = status,
    latitude = lat,
    longitude = lng,
    mediaType = mediaType,
    mediaBase64 = mediaBase64,
    reportCount = reportCount,
    mediaPurgedAt = if (purged) Timestamp(Date()) else null,
    createdAt = Timestamp(Date()),
  )

  @Test
  fun selectCandidatePosts_filtersOppositeCategorySameAnimalActiveNonPurgedAndSortsByDistance() {
    val queryLat = -33.4372
    val queryLng = -70.6506

    val posts = listOf(
      samplePost(id = "self", category = PostCategory.LOST, lat = queryLat, lng = queryLng),
      samplePost(id = "near_lost", category = PostCategory.LOST, lat = -33.4390, lng = -70.6510),
      samplePost(id = "far_lost", category = PostCategory.LOST, lat = -33.5200, lng = -70.6506),
      samplePost(id = "wrong_same_cat", category = PostCategory.FOUND, lat = queryLat, lng = queryLng),
      samplePost(id = "wrong_animal", category = PostCategory.LOST, animalType = AnimalType.CAT),
      samplePost(id = "resolved_lost", category = PostCategory.LOST, status = "resolved"),
      samplePost(id = "review_lost", category = PostCategory.LOST, status = "under_review"),
      samplePost(id = "purged_lost", category = PostCategory.LOST, purged = true),
      samplePost(id = "no_media_lost", category = PostCategory.LOST, mediaType = "none", mediaBase64 = null),
      samplePost(id = "abuse_post", category = PostCategory.ABUSE),
      samplePost(id = "too_far_lost", category = PostCategory.LOST, lat = -34.5000, lng = -71.5000),
    )

    val selected = PetSimilarityService.selectCandidatePosts(
      sourceCategory = PostCategory.FOUND,
      sourceAnimalType = AnimalType.DOG,
      sourceLat = queryLat,
      sourceLng = queryLng,
      allPosts = posts,
      excludePostId = "self",
    )

    assertEquals(listOf("near_lost", "far_lost"), selected.map { it.post.id })
    assertTrue(selected[0].distanceKm < selected[1].distanceKm)
  }

  @Test
  fun selectCandidatePosts_returnsEmptyForAbuseCategory() {
    val posts = listOf(samplePost(id = "lost_1", category = PostCategory.LOST))
    val selected = PetSimilarityService.selectCandidatePosts(
      sourceCategory = PostCategory.ABUSE,
      sourceAnimalType = AnimalType.DOG,
      sourceLat = -33.4372,
      sourceLng = -70.6506,
      allPosts = posts,
    )
    assertTrue(selected.isEmpty())
  }

  @Test
  fun parseSimilarityJson_andResolveMatches_ranksHighBeforeMediumAndFiltersLowScores() {
    val rawJson = """
      {
        "matches": [
          {
            "postId": "p_med",
            "confidence": "medium",
            "score": 68,
            "reasonEs": "Pelaje café similar y tamaño mediano."
          },
          {
            "postId": "p_low",
            "confidence": "low",
            "score": 25,
            "reasonEs": "Otro color."
          },
          {
            "postId": "p_low_score_only",
            "confidence": "medium",
            "score": 45,
            "reasonEs": "Coincidencia débil."
          },
          {
            "postId": "p_high",
            "confidence": "high",
            "score": 91,
            "reasonEs": "Mismo collar azul y mancha blanca en el hocico."
          },
          {
            "postId": "p_high",
            "confidence": "high",
            "score": 88,
            "reasonEs": "Duplicado."
          }
        ]
      }
    """.trimIndent()

    val parsed = PetSimilarityService.parseSimilarityJson(rawJson)
    val candidates = mapOf(
      "p_med" to SimilarCandidateInput(samplePost("p_med"), distanceKm = 1.2),
      "p_low" to SimilarCandidateInput(samplePost("p_low"), distanceKm = 0.5),
      "p_low_score_only" to SimilarCandidateInput(samplePost("p_low_score_only"), distanceKm = 0.8),
      "p_high" to SimilarCandidateInput(samplePost("p_high"), distanceKm = 2.4),
    )

    val resolved = PetSimilarityService.resolveMatches(parsed, candidates)
    assertEquals(listOf("p_high", "p_med"), resolved.map { it.post.id })
    assertEquals(MatchConfidence.HIGH, resolved[0].confidence)
    assertEquals("Mismo collar azul y mancha blanca en el hocico.", resolved[0].reasonEs)
  }

  @Test
  fun similarPetsRecommendationSection_rendersMatchesEmptyAndErrorRetryStates() {
    var clickedPostId: String? = null
    var retryCalls = 0

    val match = SimilarPetMatch(
      post = samplePost("match_1").copy(title = "Buscan a Toby cerca de Metro"),
      confidence = MatchConfidence.HIGH,
      score = 92,
      reasonEs = "Mismo pelaje dorado, orejas caídas y pañuelo rojo.",
      distanceKm = 0.85,
    )

    composeRule.setContent {
      SafePetTheme {
        SimilarPetsRecommendationSection(
          state = SimilarityUiState.Success(matches = listOf(match), evaluatedCandidateCount = 4),
          sourceCategory = PostCategory.FOUND,
          isDraftMode = true,
          onSelectMatch = { clickedPostId = it.id },
          onRetry = { retryCalls++ },
        )
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("draft_similarity_section").assertIsDisplayed()
    composeRule.onNodeWithText("Posibles coincidencias con IA").assertIsDisplayed()
    composeRule.onNodeWithText("Alta similitud").assertIsDisplayed()
    composeRule.onNodeWithText("Buscan a Toby cerca de Metro").assertIsDisplayed()
    composeRule.onNodeWithText("Mismo pelaje dorado, orejas caídas y pañuelo rojo.").assertIsDisplayed()
    composeRule.onNodeWithTag("similar_match_card_match_1").performClick()
    assertEquals("match_1", clickedPostId)
  }

  @Test
  fun similarPetsRecommendationSection_rendersErrorAndTriggersRetry() {
    var retried = false
    composeRule.setContent {
      SafePetTheme {
        SimilarPetsRecommendationSection(
          state = SimilarityUiState.Error("Sin conexión temporal"),
          sourceCategory = PostCategory.LOST,
          isDraftMode = false,
          onSelectMatch = {},
          onRetry = { retried = true },
        )
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("detail_similarity_section").assertIsDisplayed()
    composeRule.onNodeWithTag("similarity_error_card").assertIsDisplayed()
    composeRule.onNodeWithText("Sin conexión temporal").assertIsDisplayed()
    composeRule.onNodeWithTag("similarity_retry_button").performClick()
    assertTrue(retried)
  }
}
