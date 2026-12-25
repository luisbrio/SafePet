package com.example.ai

import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.model.AnimalType
import com.example.data.model.PostCategory
import com.example.ui.screens.PosterScanReviewContent
import com.example.ui.theme.SafePetTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PosterScannerServiceTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun parsePosterJson_extractsKaiCollageFieldsPhonesAndFourPhotoBoxes() {
    val json = """
      {
        "isPetPoster": true,
        "rejectionReasonEs": "",
        "category": "lost",
        "animalType": "dog",
        "petName": "Kai",
        "suggestedTitle": "Kai — Perro perdido en Miraflores",
        "descriptionBody": "Perro macho color blanco/amarillo, con la lengua morada. Responde al nombre Kai.",
        "locationText": "Calle Arica 2470, Sector Miraflores, Valdivia",
        "contactPhones": ["+56969083704", "+56987090008", "+56 9 6908 3704"],
        "rewardMentioned": true,
        "photoBoxes": [
          {"labelEs": "Foto 1", "yMin": 200, "xMin": 160, "yMax": 470, "xMax": 490},
          {"labelEs": "Foto 2", "yMin": 220, "xMin": 500, "yMax": 470, "xMax": 820},
          {"labelEs": "Foto 3", "yMin": 480, "xMin": 170, "yMax": 620, "xMax": 490},
          {"labelEs": "Foto 4", "yMin": 480, "xMin": 500, "yMax": 620, "xMax": 810}
        ]
      }
    """.trimIndent()

    val parsed = PosterScannerService.parsePosterJson(json)
    assertTrue(parsed.isPetPoster)
    assertEquals(PostCategory.LOST, parsed.category)
    assertEquals(AnimalType.DOG, parsed.animalType)
    assertEquals("Kai", parsed.petName)
    assertTrue(parsed.rewardMentioned)
    assertEquals(listOf("+56969083704", "+56987090008"), parsed.contactPhones)
    assertEquals(4, parsed.photoBoxes.size)
    assertEquals("Calle Arica 2470, Sector Miraflores, Valdivia", parsed.locationText)
  }

  @Test
  fun sanitizeAndComputeCropRect_handlesValidBoundsClampingAndRejectsDegenerateBoxes() {
    val valid = PosterScannerService.sanitizeAndComputeCropRect(
      box = NormalizedPhotoBox("Foto 1", yMin = 200, xMin = 100, yMax = 500, xMax = 400),
      imageWidth = 1000,
      imageHeight = 2000,
    )
    assertNotNull(valid)
    assertEquals(100, valid!!.left)
    assertEquals(400, valid.top)
    assertEquals(300, valid.width)
    assertEquals(600, valid.height)

    // Tiny sliver should be rejected
    val tiny = PosterScannerService.sanitizeAndComputeCropRect(
      box = NormalizedPhotoBox("Tiny", yMin = 100, xMin = 100, yMax = 140, xMax = 140),
      imageWidth = 1000,
      imageHeight = 1000,
    )
    assertNull(tiny)

    // Entire poster bounding box should be rejected so full poster fallback isn't duplicated
    val full = PosterScannerService.sanitizeAndComputeCropRect(
      box = NormalizedPhotoBox("Full", yMin = 0, xMin = 0, yMax = 995, xMax = 990),
      imageWidth = 1000,
      imageHeight = 1000,
    )
    assertNull(full)
  }

  @Test
  fun buildDraftDescription_respectsPhonePrivacyToggleAndAvoidsDuplication() {
    val withoutPhones = PosterScannerService.buildDraftDescription(
      descriptionBody = "Perro blanco/amarillo con lengua morada.",
      rewardMentioned = true,
      includePhones = false,
      phonesText = "+56969083704",
      locationText = "Calle Arica 2470, Valdivia",
    )
    assertFalse(withoutPhones.contains("+56969083704"))
    assertTrue(withoutPhones.contains("Se ofrece recompensa"))
    assertTrue(withoutPhones.contains("Calle Arica 2470, Valdivia"))

    val withPhones = PosterScannerService.buildDraftDescription(
      descriptionBody = "Perro blanco/amarillo con lengua morada.",
      rewardMentioned = false,
      includePhones = true,
      phonesText = "+56969083704 • +56987090008",
      locationText = "Valdivia",
    )
    assertTrue(withPhones.contains("Contacto del cartel: +56969083704 • +56987090008"))
    assertFalse(withPhones.contains("recompensa"))
  }

  @Test
  fun posterScanReviewContent_allowsSelectingCropAndTogglingPhonesWithPrivacyNotice() {
    val bmp1 = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
    val bmp2 = Bitmap.createBitmap(180, 140, Bitmap.Config.ARGB_8888)
    val fullBmp = Bitmap.createBitmap(240, 320, Bitmap.Config.ARGB_8888)

    val result = PosterScanResult(
      parsed = ParsedPosterData(
        isPetPoster = true,
        rejectionReasonEs = "",
        category = PostCategory.LOST,
        animalType = AnimalType.DOG,
        petName = "Kai",
        suggestedTitle = "Kai — Perro perdido",
        descriptionBody = "Macho blanco/amarillo, lengua morada.",
        locationText = "Calle Arica 2470, Valdivia",
        contactPhones = listOf("+56969083704"),
        rewardMentioned = true,
        photoBoxes = emptyList(),
      ),
      crops = listOf(
        CroppedPosterPhoto("crop_0", "Foto 1", bmp1, isFullPoster = false),
        CroppedPosterPhoto("crop_1", "Foto 2", bmp2, isFullPoster = false),
        CroppedPosterPhoto("full_poster", "Cartel completo", fullBmp, isFullPoster = true),
      ),
    )

    var confirmedBitmap: Bitmap? = null
    var confirmedDescription = ""

    composeRule.setContent {
      SafePetTheme {
        PosterScanReviewContent(
          result = result,
          isFinalizing = false,
          onRescan = {},
          onConfirmDraft = { _, _, _, desc, _, selectedBmp ->
            confirmedDescription = desc
            confirmedBitmap = selectedBmp
          },
        )
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithText("Detectamos 2 fotos — elige la mejor:").assertIsDisplayed()
    composeRule.onNodeWithTag("poster_crop_option_crop_1").performClick()

    composeRule.onNodeWithTag("poster_phones_privacy_card").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("poster_include_phones_switch").performScrollTo().performClick()

    composeRule.onNodeWithTag("poster_use_draft_button").performClick()

    assertTrue(confirmedBitmap === bmp2)
    assertTrue(confirmedDescription.contains("+56969083704"))
    assertTrue(confirmedDescription.contains("recompensa"))
  }
}
