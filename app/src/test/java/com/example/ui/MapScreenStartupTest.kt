package com.example.ui

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AnimalType
import com.example.data.model.PetPost
import com.example.data.model.PostCategory
import com.example.ui.components.DEFAULT_COMMUNITY_MAP_ZOOM
import com.example.ui.components.InteractivePinPickerMap
import com.example.ui.components.PinSymbolKind
import com.example.ui.components.SafePetCommunityMap
import com.example.ui.components.SafeRegisterReceiver
import com.example.ui.components.createSolidCategoryPinBitmap
import com.example.ui.components.solidPinSpecFor
import com.example.ui.screens.MainFeatureScreen
import com.example.ui.theme.SafePetTheme
import com.example.util.GeoPointData
import com.example.util.NearbyNotificationManager
import com.example.util.safepetPrefs
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.Timestamp
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.modules.NetworkAvailabliltyCheck
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.views.MapView
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MapScreenStartupTest {

  @get:Rule
  val composeRule = createAndroidComposeRule<ComponentActivity>()

  @Before
  fun ensureFirebaseInit() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    if (FirebaseApp.getApps(ctx).isEmpty()) {
      FirebaseApp.initializeApp(
        ctx,
        FirebaseOptions.Builder()
          .setApplicationId("com.aistudio.huellitas.mprkvw")
          .setProjectId("gen-lang-client-0097715137")
          .setApiKey("fake-api-key")
          .build(),
      )
    }
  }

  @Test
  fun safeRegisterReceiver_handlesRegistrationUnregisterAndDestroyIdempotently() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val receiverWrapper = SafeRegisterReceiver(ctx)
    val br = object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) = Unit
    }
    val filter = IntentFilter(Intent.ACTION_MEDIA_MOUNTED).apply {
      addDataScheme("file")
    }
    receiverWrapper.registerReceiver(br, filter)
    // Duplicate unregister and destroy must not throw IllegalArgumentException
    receiverWrapper.unregisterReceiver(br)
    receiverWrapper.unregisterReceiver(br)
    receiverWrapper.destroy()
  }

  @Test
  fun mapView_withSafeRegisterReceiver_lifecycleAndDetach_succeeds() {
    val appCtx = ApplicationProvider.getApplicationContext<Context>()
    val provider = MapTileProviderBasic(
      SafeRegisterReceiver(appCtx),
      NetworkAvailabliltyCheck(appCtx),
      TileSourceFactory.MAPNIK,
      appCtx,
      null,
    )
    val mapView = MapView(composeRule.activity, provider).apply {
      setDestroyMode(false)
    }
    mapView.onResume()
    mapView.onPause()
    mapView.onDetach()
    mapView.onDetach()
  }

  @Test
  fun safePetCommunityMap_composesTogglesAndDisposesCleanly() {
    val samplePosts = listOf(
      PetPost(
        id = "p1",
        authorId = "u1",
        authorName = "Ana",
        category = PostCategory.LOST.key,
        animalType = AnimalType.DOG.key,
        title = "Perrito perdido",
        description = "Visto cerca del parque",
        status = "active",
        latitude = -33.4372,
        longitude = -70.6506,
        locationLabel = "Parque Forestal",
        createdAt = Timestamp.now(),
      )
    )

    var showMap by mutableStateOf(true)
    composeRule.setContent {
      SafePetTheme {
        if (showMap) {
          SafePetCommunityMap(
            posts = samplePosts,
            selectedPostId = "p1",
            userLocation = GeoPointData(-33.4372, -70.6506, "Santiago"),
            cameraTarget = GeoPointData(-33.4372, -70.6506, "Santiago"),
            cameraMoveNonce = 1,
            onPostSelected = {},
            onMapTapBackground = {},
          )
        }
      }
    }
    composeRule.waitForIdle()

    composeRule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
    composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
    composeRule.waitForIdle()

    showMap = false
    composeRule.waitForIdle()

    showMap = true
    composeRule.waitForIdle()
  }

  @Test
  fun interactivePinPickerMap_composes_cleanly() {
    composeRule.setContent {
      SafePetTheme {
        InteractivePinPickerMap(
          initialLatitude = -33.4372,
          initialLongitude = -70.6506,
          recenterNonce = 0,
          onCoordinatesChanged = { _, _ -> },
        )
      }
    }
    composeRule.waitForIdle()
  }

  @Test
  fun mainFeatureScreen_mountsCleanly() {
    composeRule.setContent {
      SafePetTheme {
        MainFeatureScreen(
          currentUserId = "test-user-123",
        )
      }
    }
    composeRule.waitForIdle()
  }

  @Test
  fun mainFeatureScreen_rendersRedesignedHeaderFiltersBottomBarAndSwitchesTabs() {
    composeRule.setContent {
      SafePetTheme {
        MainFeatureScreen(
          currentUserId = "test-user-123",
        )
      }
    }
    composeRule.waitUntil(timeoutMillis = 5_000) {
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      composeRule.onAllNodesWithTag("main_top_wordmark").fetchSemanticsNodes().isNotEmpty()
    }

    // Floating top header: SafePet logo, [Mapa | Adopción] switcher, profile avatar
    composeRule.onNodeWithTag("main_top_wordmark").assertIsDisplayed()
    composeRule.onNodeWithTag("nav_tab_map").assertIsDisplayed().assertIsSelected()
    composeRule.onNodeWithTag("nav_tab_adoption").assertIsDisplayed().assertIsNotSelected()
    composeRule.onNodeWithTag("profile_button").assertIsDisplayed()

    // Filter pills underneath header + dedicated always-visible VETS toggle pill below them
    composeRule.onNodeWithTag("filter_chip_all").assertIsDisplayed()
    composeRule.onNodeWithTag("filter_chip_lost").assertIsDisplayed()
    composeRule.onNodeWithTag("filter_chip_found").assertIsDisplayed()
    composeRule.onNodeWithTag("filter_vet_clinics_chip").assertDoesNotExist()
    composeRule.onNodeWithTag("vet_clinics_toggle").assertIsDisplayed().assertIsOn()
    composeRule.onNodeWithText("VETS").assertIsDisplayed()

    // Tapping the VETS toggle switches clinic visibility OFF and back ON cleanly
    composeRule.onNodeWithTag("vet_clinics_toggle").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("vet_clinics_toggle").assertIsOff()
    composeRule.onNodeWithTag("vet_clinics_toggle").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("vet_clinics_toggle").assertIsOn()

    // Bottom map overlays above bar
    composeRule.onNodeWithTag("active_posts_count_pill").assertIsDisplayed()
    composeRule.onNodeWithTag("recenter_gps_button").assertIsDisplayed()

    // Floating 5-slot bottom bar with centered circular Publish button
    composeRule.onNodeWithTag("bottom_nav_map").assertIsDisplayed()
    composeRule.onNodeWithTag("toggle_list_map_button").assertIsDisplayed()
    composeRule.onNodeWithTag("publish_fab").assertIsDisplayed()
    composeRule.onNodeWithText("Publicar").assertIsDisplayed()
    composeRule.onNodeWithTag("alerts_button").assertIsDisplayed()
    composeRule.onNodeWithTag("bottom_nav_profile").assertIsDisplayed()

    // Switch to Adoption gallery via top switcher
    composeRule.onNodeWithTag("nav_tab_adoption").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("nav_tab_adoption").assertIsSelected()
    composeRule.onNodeWithTag("nav_tab_map").assertIsNotSelected()
    composeRule.onNodeWithText("Adopción responsable").assertIsDisplayed()

    // Switch back to Map via bottom bar
    composeRule.onNodeWithTag("bottom_nav_map").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("active_posts_count_pill").assertIsDisplayed()

    // Switch to List mode via bottom bar
    composeRule.onNodeWithTag("toggle_list_map_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("active_posts_count_pill").assertDoesNotExist()
    composeRule.onNodeWithTag("vet_clinics_toggle").assertDoesNotExist()
  }

  @Test
  @org.robolectric.annotation.Config(qualifiers = "w360dp-h740dp-xhdpi")
  fun mainFeatureScreen_topModeSwitcher_doesNotClipAdoptionOnCompactWidth() {
    composeRule.setContent {
      SafePetTheme {
        MainFeatureScreen(
          currentUserId = "test-user-123",
        )
      }
    }
    composeRule.waitUntil(timeoutMillis = 5_000) {
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      composeRule.onAllNodesWithTag("nav_tab_adoption").fetchSemanticsNodes().isNotEmpty()
    }

    val adoptionTab = composeRule.onNodeWithTag("nav_tab_adoption").fetchSemanticsNode()
    val adoptionTextNode = composeRule.onNodeWithText("Adopción", useUnmergedTree = true).fetchSemanticsNode()
    val textLayoutResults = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
    adoptionTextNode.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action?.invoke(textLayoutResults)

    org.junit.Assert.assertTrue(
      "Expected TextLayoutResult for Adopción",
      textLayoutResults.isNotEmpty(),
    )
    val logoNode = composeRule.onNodeWithTag("main_top_wordmark").fetchSemanticsNode()
    val mapTab = composeRule.onNodeWithTag("nav_tab_map").fetchSemanticsNode()
    val profileNode = composeRule.onNodeWithTag("profile_button").fetchSemanticsNode()
    val dm = androidx.test.core.app.ApplicationProvider.getApplicationContext<Context>().resources.displayMetrics
    val d = dm.density
    val availableBetweenLogoAndProfileDp = (profileNode.boundsInRoot.left - logoNode.boundsInRoot.right) / d
    val logoWidthDp = logoNode.boundsInRoot.width / d

    org.junit.Assert.assertTrue(
      "Expected compact logo width (~90dp) on 360dp screen, got ${logoWidthDp}dp",
      logoWidthDp in 82f..96f,
    )
    org.junit.Assert.assertTrue(
      "Expected at least 196dp between logo and avatar on 360dp screen for [Mapa | Adopción], got ${availableBetweenLogoAndProfileDp}dp",
      availableBetweenLogoAndProfileDp >= 196f,
    )
    org.junit.Assert.assertTrue(
      "Expected 'Adopción' tab not to overlap 'Mapa' tab",
      adoptionTab.boundsInRoot.left >= mapTab.boundsInRoot.right - 1f,
    )
    org.junit.Assert.assertTrue(
      "Expected 'Adopción' text right edge (${adoptionTextNode.boundsInRoot.right / d}dp) inside tab (${adoptionTab.boundsInRoot.right / d}dp)",
      adoptionTextNode.boundsInRoot.right <= adoptionTab.boundsInRoot.right + 1f,
    )
    org.junit.Assert.assertTrue(
      "Expected 'Adopción' tab (${adoptionTab.boundsInRoot.right / d}dp) to stay left of avatar (${profileNode.boundsInRoot.left / d}dp)",
      adoptionTab.boundsInRoot.right <= profileNode.boundsInRoot.left,
    )
  }

  @Test
  fun nearbyNotificationManager_postsNotificationWithVectorSmallIcon() = runTest {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val shadowApp = Shadows.shadowOf(ctx.applicationContext as android.app.Application)
    shadowApp.grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    val nearbyPost = PetPost(
      id = "post-notif-1",
      authorId = "other-user",
      authorName = "Camila",
      category = PostCategory.LOST.key,
      animalType = AnimalType.CAT.key,
      title = "Gatita perdida",
      description = "Se extravió cerca de la plaza",
      status = "active",
      latitude = -33.4380,
      longitude = -70.6510,
      locationLabel = "Plaza Italia",
      createdAt = Timestamp.now(),
    )

    val notified = NearbyNotificationManager.notifyIfNewNearbyPosts(
      context = ctx,
      posts = listOf(nearbyPost),
      currentUserId = "me-user",
      userLat = -33.4372,
      userLng = -70.6506,
      radiusKm = 5,
      notificationsEnabled = true,
    )

    assertEquals(1, notified.size)
  }

  @Test
  fun safePetCommunityMap_rendersVetClinicsAlongsidePetPosts() {
    val samplePost = PetPost(
      id = "p1",
      authorId = "u1",
      authorName = "Ana",
      category = PostCategory.LOST.key,
      animalType = AnimalType.DOG.key,
      title = "Perrito perdido",
      description = "Visto cerca del parque",
      status = "active",
      latitude = -33.4372,
      longitude = -70.6506,
      locationLabel = "Parque Forestal",
      createdAt = Timestamp.now(),
    )
    val sampleClinic = com.example.data.model.VetClinic(
      id = "gp_vet_1",
      placeId = "vet_1",
      name = "Clínica Veterinaria Central",
      latitude = -33.4385,
      longitude = -70.6490,
      shortAddress = "Av. Libertador 220",
      rating = 4.7,
      userRatingCount = 85,
    )

    composeRule.setContent {
      SafePetTheme {
        SafePetCommunityMap(
          posts = listOf(samplePost),
          selectedPostId = null,
          userLocation = GeoPointData(-33.4372, -70.6506, "Santiago"),
          cameraTarget = GeoPointData(-33.4372, -70.6506, "Santiago"),
          cameraMoveNonce = 1,
          onPostSelected = {},
          onMapTapBackground = {},
          vetClinics = listOf(sampleClinic),
          selectedVetClinicId = sampleClinic.id,
          onVetClinicSelected = {},
        )
      }
    }
    composeRule.waitForIdle()
  }

  @Test
  fun vetClinicDetailSheet_displaysAddressAndGoogleReviews() {
    val clinic = com.example.data.model.VetClinic(
      id = "gp_vet_1",
      placeId = "vet_1",
      name = "Veterinaria Huella Feliz",
      latitude = -33.4385,
      longitude = -70.6490,
      shortAddress = "Calle Merced 450",
    )
    val details = com.example.data.model.VetClinicDetails(
      clinic = clinic,
      formattedAddress = "Calle Merced 450, Santiago, Chile",
      phoneNumber = "+56 2 2222 1111",
      rating = 4.8,
      userRatingCount = 120,
      openNow = true,
      reviews = listOf(
        com.example.data.model.VetGoogleReview(
          authorName = "Mateo R.",
          rating = 5,
          relativeTime = "hace 3 días",
          text = "Muy cariñosos y rápidos en urgencias.",
        )
      ),
    )

    composeRule.setContent {
      SafePetTheme {
        com.example.ui.screens.VetClinicDetailSheet(
          clinic = clinic,
          detailState = com.example.ui.viewmodel.UiState.Success(details),
          userLocation = GeoPointData(-33.4372, -70.6506, "Santiago"),
          onRetry = {},
          onDismiss = {},
        )
      }
    }
    composeRule.waitForIdle()
  }

  @Test
  fun authScreen_rendersAttachedHeroAndReadableCopyWithoutQuote() {
    composeRule.setContent {
      SafePetTheme {
        com.example.ui.screens.AuthScreen(onAuthSuccess = {})
      }
    }
    composeRule.waitUntil(timeoutMillis = 5_000) {
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      composeRule.onAllNodesWithTag("auth_wordmark_logo").fetchSemanticsNodes().isNotEmpty()
    }
    composeRule.onNodeWithText("No te preocupes", substring = true).assertDoesNotExist()
    composeRule.onNodeWithTag("auth_wordmark_logo").assertIsDisplayed()
    composeRule.onNodeWithContentDescription("SafePet").assertIsDisplayed()
    composeRule.onNodeWithText("Mapa solidario para reunir mascotas con sus familias, combatir el maltrato animal y promover la adopción responsable.").assertIsDisplayed()
    composeRule.onNodeWithText("Mapa GPS").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("Fotos y videos").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("Alertas cercanas").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("email_auth_submit_button").assertDoesNotExist()
  }

  @Test
  fun adoptionUiState_sortsByGeographicProximityAndAppliesFilters() {
    val farDog = com.example.data.model.AdoptionPost(
      id = "adopt_far",
      authorId = "u1",
      authorName = "Carlos",
      petName = "Thor",
      animalType = com.example.data.model.AdoptionAnimalType.DOG.key,
      sex = com.example.data.model.PetSex.MALE.key,
      ageGroup = com.example.data.model.PetAgeGroup.ADULT.key,
      size = com.example.data.model.PetSize.LARGE.key,
      description = "Perro grande y tranquilo",
      vaccinated = true,
      sterilized = true,
      status = "available",
      latitude = -33.5200,
      longitude = -70.6506,
      locationLabel = "La Cisterna",
    )
    val nearCat = com.example.data.model.AdoptionPost(
      id = "adopt_near_cat",
      authorId = "u2",
      authorName = "Valeria",
      petName = "Mishi",
      animalType = com.example.data.model.AdoptionAnimalType.CAT.key,
      sex = com.example.data.model.PetSex.FEMALE.key,
      ageGroup = com.example.data.model.PetAgeGroup.PUPPY.key,
      size = com.example.data.model.PetSize.SMALL.key,
      description = "Gatita juguetona",
      vaccinated = false,
      sterilized = false,
      status = "available",
      latitude = -33.4375,
      longitude = -70.6508,
      locationLabel = "Plaza de Armas",
    )
    val adoptedCat = nearCat.copy(
      id = "adopt_done",
      petName = "Copito",
      status = "adopted",
    )

    val state = com.example.ui.viewmodel.AdoptionUiState(
      adoptionsState = com.example.ui.viewmodel.UiState.Success(listOf(farDog, adoptedCat, nearCat)),
      userLocation = GeoPointData(-33.4372, -70.6506, "Centro"),
    )

    // Hides adopted by default and sorts nearest first
    assertEquals(listOf("adopt_near_cat", "adopt_far"), state.filteredAdoptions.map { it.id })

    // Filter by CAT
    val catFiltered = state.copy(
      filters = com.example.data.model.AdoptionFilterState(
        animalType = com.example.data.model.AdoptionAnimalType.CAT,
      )
    )
    assertEquals(listOf("adopt_near_cat"), catFiltered.filteredAdoptions.map { it.id })

    // Filter by vaccinated DOG
    val dogVaccinated = state.copy(
      filters = com.example.data.model.AdoptionFilterState(
        animalType = com.example.data.model.AdoptionAnimalType.DOG,
        onlyVaccinated = true,
      )
    )
    assertEquals(listOf("adopt_far"), dogVaccinated.filteredAdoptions.map { it.id })

    // Include adopted when toggled
    val withAdopted = state.copy(
      filters = com.example.data.model.AdoptionFilterState(showAdopted = true)
    )
    assertEquals(3, withAdopted.filteredAdoptions.size)
  }

  @Test
  fun adoptionGalleryDetailAndChatScreens_renderCoreAdoptionWorkflow() {
    val sampleAdoption = com.example.data.model.AdoptionPost(
      id = "adopt_1",
      authorId = "owner_1",
      authorName = "Sofía",
      petName = "Canela",
      animalType = com.example.data.model.AdoptionAnimalType.DOG.key,
      sex = com.example.data.model.PetSex.FEMALE.key,
      ageGroup = com.example.data.model.PetAgeGroup.YOUNG.key,
      size = com.example.data.model.PetSize.MEDIUM.key,
      breed = "Quiltro",
      description = "Muy cariñosa y acostumbrada a pasear con correa.",
      vaccinated = true,
      sterilized = true,
      status = "available",
      latitude = -33.4380,
      longitude = -70.6510,
      locationLabel = "Barrio Lastarria",
      commentCount = 1L,
    )
    val sampleComment = com.example.data.model.AdoptionComment(
      id = "c1",
      adoptionId = "adopt_1",
      adoptionStatus = "available",
      authorId = "user_2",
      authorName = "Diego",
      text = "¿Convive bien con otros perritos?",
    )
    val sampleChat = com.example.data.model.AdoptionChat(
      id = "adopt_1_user_2",
      adoptionId = "adopt_1",
      petName = "Canela",
      animalType = com.example.data.model.AdoptionAnimalType.DOG.key,
      ownerId = "owner_1",
      ownerName = "Sofía",
      adopterId = "user_2",
      adopterName = "Diego",
      participantIds = listOf("owner_1", "user_2"),
      lastMessage = "Hola, me encantaría conocer a Canela",
      lastSenderId = "user_2",
      messageCount = 1L,
    )
    val sampleMessage = com.example.data.model.AdoptionMessage(
      id = "m1",
      chatId = sampleChat.id,
      senderId = "user_2",
      senderName = "Diego",
      participantIds = listOf("owner_1", "user_2"),
      text = "Hola Sofía, ¿podríamos coordinar para visitar a Canela?",
    )

    var screenMode by mutableStateOf("gallery")
    composeRule.setContent {
      SafePetTheme {
        when (screenMode) {
          "gallery" -> {
            com.example.ui.screens.AdoptionGalleryScreen(
              uiState = com.example.ui.viewmodel.AdoptionUiState(
                adoptionsState = com.example.ui.viewmodel.UiState.Success(listOf(sampleAdoption)),
                userLocation = GeoPointData(-33.4372, -70.6506, "Santiago"),
              ),
              currentUserId = "user_2",
              onSelectAnimalType = {},
              onUpdateFilters = {},
              onResetFilters = {},
              onToggleLayout = {},
              onOpenAdoptionDetail = {},
              onStartPrivateChat = {},
              onPublishAdoptionClick = {},
            )
          }
          "detail" -> {
            com.example.ui.screens.AdoptionDetailSheet(
              adoption = sampleAdoption,
              currentUserId = "user_2",
              userLocation = GeoPointData(-33.4372, -70.6506, "Santiago"),
              commentsState = com.example.ui.viewmodel.UiState.Success(listOf(sampleComment)),
              isSubmittingComment = false,
              isOpeningChat = false,
              onSendComment = { _, _ -> },
              onStartPrivateChat = {},
              onMarkAsAdopted = {},
              onDeleteAdoption = {},
              onReportAdoption = { _, _ -> },
              onDismiss = {},
            )
          }
          "chat" -> {
            com.example.ui.screens.AdoptionChatThreadScreen(
              chat = sampleChat,
              linkedAdoption = sampleAdoption,
              currentUserId = "user_2",
              messagesState = com.example.ui.viewmodel.UiState.Success(listOf(sampleMessage)),
              isSending = false,
              onSendMessage = { _, _ -> },
              onBack = {},
            )
          }
        }
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithText("Adopción responsable").assertIsDisplayed()
    composeRule.onNodeWithText("Canela").assertIsDisplayed()

    screenMode = "detail"
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("start_adoption_dm_button").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("adoption_detail_list")
      .performScrollToNode(hasText("¿Convive bien con otros perritos?"))
    composeRule.onNodeWithText("¿Convive bien con otros perritos?").assertIsDisplayed()

    screenMode = "chat"
    composeRule.waitForIdle()
    composeRule.onNodeWithText("Hola Sofía, ¿podríamos coordinar para visitar a Canela?").assertIsDisplayed()
  }

  @Test
  fun reportedMedia_showsBlurOverlayAndReportAdoptionButtonOpensDialog() {
    val sampleBitmap = android.graphics.Bitmap.createBitmap(32, 32, android.graphics.Bitmap.Config.ARGB_8888).apply {
      eraseColor(android.graphics.Color.CYAN)
    }
    val baos = java.io.ByteArrayOutputStream()
    sampleBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, baos)
    val validPngBase64 = android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP)

    val decoded = com.example.util.MediaHelper.decodeBase64Bitmap(validPngBase64)
    org.junit.Assert.assertNotNull(decoded)
    val blurred = com.example.util.MediaHelper.createBlurredPreviewBitmap(decoded!!)
    org.junit.Assert.assertNotNull(blurred)

    val reportedPost = PetPost(
      id = "post_blur_1",
      authorId = "author_1",
      authorName = "Ana",
      category = PostCategory.LOST.key,
      animalType = AnimalType.DOG.key,
      title = "Perrito reportado",
      description = "Publicación con una denuncia para verificar difuminado.",
      status = "active",
      latitude = -33.4372,
      longitude = -70.6506,
      locationLabel = "Centro",
      mediaType = "image",
      mediaBase64 = validPngBase64,
      reportCount = 2L,
      createdAt = Timestamp.now(),
    )

    val reportedAdoption = com.example.data.model.AdoptionPost(
      id = "adopt_blur_1",
      authorId = "owner_1",
      authorName = "Sofía",
      petName = "Pelusa",
      animalType = com.example.data.model.AdoptionAnimalType.CAT.key,
      sex = com.example.data.model.PetSex.FEMALE.key,
      ageGroup = com.example.data.model.PetAgeGroup.YOUNG.key,
      size = com.example.data.model.PetSize.SMALL.key,
      description = "Gatita en adopción con una denuncia para probar difuminado.",
      vaccinated = true,
      sterilized = true,
      status = "available",
      latitude = -33.4380,
      longitude = -70.6510,
      locationLabel = "Providencia",
      photoBase64 = validPngBase64,
      reportCount = 1L,
    )

    var showAdoptionDetail by mutableStateOf(false)
    composeRule.setContent {
      SafePetTheme {
        if (!showAdoptionDetail) {
          com.example.ui.components.PostMediaViewer(post = reportedPost)
        } else {
          com.example.ui.screens.AdoptionDetailSheet(
            adoption = reportedAdoption,
            currentUserId = "viewer_2",
            userLocation = GeoPointData(-33.4372, -70.6506, "Santiago"),
            commentsState = com.example.ui.viewmodel.UiState.Success(emptyList()),
            isSubmittingComment = false,
            isOpeningChat = false,
            alreadyReported = false,
            onSendComment = { _, _ -> },
            onStartPrivateChat = {},
            onMarkAsAdopted = {},
            onDeleteAdoption = {},
            onReportAdoption = { _, _ -> },
            onDismiss = {},
          )
        }
      }
    }
    composeRule.waitUntil(timeoutMillis = 5_000) {
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      composeRule.onAllNodesWithTag("blurred_post_viewer_post_blur_1", useUnmergedTree = true)
        .fetchSemanticsNodes()
        .isNotEmpty()
    }
    composeRule.onNodeWithTag("blurred_post_viewer_post_blur_1", useUnmergedTree = true).assertIsDisplayed()

    showAdoptionDetail = true
    composeRule.waitUntil(timeoutMillis = 5_000) {
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      composeRule.onAllNodesWithText("Imagen difuminada por denuncia", useUnmergedTree = true)
        .fetchSemanticsNodes()
        .isNotEmpty()
    }
    composeRule.onNodeWithText("Imagen difuminada por denuncia", useUnmergedTree = true).assertIsDisplayed()
    composeRule.onNodeWithTag("report_adoption_button").assertIsDisplayed()
    composeRule.onNodeWithTag("report_adoption_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("confirm_report_button").assertIsDisplayed()
  }

  @Test
  fun authorEditFlows_prefillAndSaveEditsForPostsAndAdoptions() {
    val sampleBitmap = android.graphics.Bitmap.createBitmap(24, 24, android.graphics.Bitmap.Config.ARGB_8888).apply {
      eraseColor(android.graphics.Color.MAGENTA)
    }
    val baos = java.io.ByteArrayOutputStream()
    sampleBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, baos)
    val validPngBase64 = android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP)

    val myPost = PetPost(
      id = "post_my_1",
      authorId = "author_1",
      authorName = "Ana",
      category = PostCategory.LOST.key,
      animalType = AnimalType.DOG.key,
      title = "Título original",
      description = "Descripción original de mi mascota.",
      status = "active",
      latitude = -33.4372,
      longitude = -70.6506,
      locationLabel = "Plaza Ñuñoa",
      manualLocation = true,
      mediaType = "image",
      mediaBase64 = validPngBase64,
      createdAt = Timestamp.now(),
    )

    val myAdoption = com.example.data.model.AdoptionPost(
      id = "adopt_my_1",
      authorId = "author_1",
      authorName = "Ana",
      petName = "Toby",
      animalType = com.example.data.model.AdoptionAnimalType.DOG.key,
      sex = com.example.data.model.PetSex.MALE.key,
      ageGroup = com.example.data.model.PetAgeGroup.YOUNG.key,
      size = com.example.data.model.PetSize.MEDIUM.key,
      breed = "Quiltro",
      description = "Muy juguetón y cariñoso.",
      vaccinated = true,
      sterilized = false,
      status = "available",
      latitude = -33.4372,
      longitude = -70.6506,
      locationLabel = "Providencia",
      manualLocation = true,
      photoBase64 = validPngBase64,
    )

    var step by mutableStateOf("post_detail")
    var savedPostTitle: String? = null
    var savedPostMediaType: String? = null
    var savedAdoptionName: String? = null
    var savedAdoptionPhoto: String? = null

    composeRule.setContent {
      SafePetTheme {
        when (step) {
          "post_detail" -> {
            com.example.ui.screens.PostDetailSheet(
              post = myPost,
              currentUserId = "author_1",
              userLocation = GeoPointData(-33.4372, -70.6506, "Santiago"),
              commentsState = com.example.ui.viewmodel.UiState.Success(emptyList()),
              isSubmittingComment = false,
              onSendComment = { _, _ -> },
              onMarkResolved = {},
              onEditPost = { step = "post_edit" },
              onDeletePost = {},
              onReportPost = { _, _ -> },
              onCenterOnMap = {},
              onDismiss = {},
            )
          }
          "post_edit" -> {
            com.example.ui.screens.PublishPostSheet(
              initialLocation = GeoPointData(myPost.latitude, myPost.longitude, myPost.locationLabel),
              isGpsAcquired = false,
              isPublishing = false,
              editingPost = myPost,
              onRequestRefreshGps = {},
              onPublish = { _, _, _, _, _, _, _, _, _ -> },
              onSaveEdit = { _, _, _, title, _, _, _, _, _, _, mediaType, _, _ ->
                savedPostTitle = title
                savedPostMediaType = mediaType
              },
              onDismiss = {},
            )
          }
          "adoption_detail" -> {
            com.example.ui.screens.AdoptionDetailSheet(
              adoption = myAdoption,
              currentUserId = "author_1",
              userLocation = GeoPointData(-33.4372, -70.6506, "Santiago"),
              commentsState = com.example.ui.viewmodel.UiState.Success(emptyList()),
              isSubmittingComment = false,
              isOpeningChat = false,
              onSendComment = { _, _ -> },
              onStartPrivateChat = {},
              onMarkAsAdopted = {},
              onEditAdoption = { step = "adoption_edit" },
              onDeleteAdoption = {},
              onReportAdoption = { _, _ -> },
              onDismiss = {},
            )
          }
          "adoption_edit" -> {
            com.example.ui.screens.PublishAdoptionSheet(
              initialLocation = GeoPointData(myAdoption.latitude, myAdoption.longitude, myAdoption.locationLabel),
              isGpsAcquired = false,
              isPublishing = false,
              editingAdoption = myAdoption,
              onRequestRefreshGps = {},
              onPublish = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
              onSaveEdit = { _, petName, _, _, _, _, _, _, _, _, _, _, _, _, _, photoBase64 ->
                savedAdoptionName = petName
                savedAdoptionPhoto = photoBase64
              },
              onDismiss = {},
            )
          }
        }
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("edit_post_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("publish_title_input").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("remove_post_media_button").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("submit_publish_button").performClick()
    composeRule.waitForIdle()
    assertEquals("Título original", savedPostTitle)
    assertEquals("none", savedPostMediaType)

    step = "adoption_detail"
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("edit_adoption_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("adoption_pet_name_input").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("submit_adoption_button").performClick()
    composeRule.waitForIdle()
    assertEquals("Toby", savedAdoptionName)
    assertEquals(validPngBase64, savedAdoptionPhoto)
  }

  @Test
  fun appNavigation_gatesFirstLaunchWithTermsAndConditionsBeforeAccountCreation() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    kotlinx.coroutines.runBlocking {
      ctx.safepetPrefs.edit { it.clear() }
    }
    com.google.firebase.auth.FirebaseAuth.getInstance().signOut()

    composeRule.setContent {
      SafePetTheme {
        com.example.AppNavigation(
          initialOpenPostId = null,
          onConsumeInitialPostId = {},
        )
      }
    }

    composeRule.waitUntil(timeoutMillis = 5_000) {
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      composeRule.onAllNodesWithTag("terms_acceptance_screen").fetchSemanticsNodes().isNotEmpty()
    }

    // Account creation / login must be blocked until terms are accepted
    composeRule.onNodeWithTag("terms_acceptance_screen").assertIsDisplayed()
    composeRule.onNodeWithTag("google_sign_in_button").assertDoesNotExist()

    // Official Ley 21.020 button is visible and accept button starts disabled
    composeRule.onNodeWithTag("law_21020_link_button").assertIsDisplayed()
    composeRule.onNodeWithTag("terms_accept_button").assertIsNotEnabled()

    // Check acceptance box -> button becomes enabled -> continue to AuthScreen
    composeRule.onNodeWithTag("terms_accept_checkbox").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("terms_accept_button").assertIsEnabled().performClick()

    composeRule.waitUntil(timeoutMillis = 5_000) {
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      composeRule.onAllNodesWithTag("google_sign_in_button").fetchSemanticsNodes().isNotEmpty()
    }

    val accepted = kotlinx.coroutines.runBlocking {
      com.example.util.LegalPreferences.isCurrentTermsAccepted(ctx)
    }
    org.junit.Assert.assertTrue(accepted)

    // User can still inspect Terms & Ley 21.020 in read-only mode from AuthScreen
    composeRule.onNodeWithTag("auth_view_terms_button").performScrollTo().assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("terms_back_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
  }

  @Test
  fun termsAcceptanceScreen_containsCreatorDisclaimerStrictUsesChileLawAndLey21020Link() {
    assertEquals("1.1", com.example.util.LegalPreferences.CURRENT_TERMS_VERSION)
    assertEquals(
      "https://www.bcn.cl/leychile/navegar?idNorma=1106037",
      com.example.util.LegalPreferences.LEY_21020_URL,
    )

    composeRule.setContent {
      SafePetTheme {
        com.example.ui.screens.TermsAcceptanceScreen(
          isReadOnly = false,
          onAccepted = {},
        )
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithText("Chile • v1.1").assertIsDisplayed()

    composeRule.onNodeWithTag("terms_scroll_list")
      .performScrollToNode(hasText("1. Finalidad Exclusiva y Uso Permitido"))
    composeRule.onNodeWithText("1. Finalidad Exclusiva y Uso Permitido").assertIsDisplayed()

    composeRule.onNodeWithTag("terms_scroll_list")
      .performScrollToNode(hasText("2. Descargo Total de Responsabilidad del Creador"))
    composeRule.onNodeWithText("2. Descargo Total de Responsabilidad del Creador").assertIsDisplayed()
    composeRule.onNodeWithText(
      "Responsabilidad exclusiva del usuario por el contenido publicado",
      substring = true,
    ).assertIsDisplayed()
    composeRule.onNodeWithText(
      "derechos de autor o permisos necesarios",
      substring = true,
    ).assertIsDisplayed()

    composeRule.onNodeWithTag("terms_scroll_list")
      .performScrollToNode(hasText("4. Ley N° 21.020 de Tenencia Responsable (Chile)"))
    composeRule.onNodeWithText("4. Ley N° 21.020 de Tenencia Responsable (Chile)").assertIsDisplayed()

    composeRule.onNodeWithTag("terms_scroll_list")
      .performScrollToNode(hasText("5. Privacidad, Geolocalización y Seguridad Personal"))
    composeRule.onNodeWithText("5. Privacidad, Geolocalización y Seguridad Personal").assertIsDisplayed()
    composeRule.onNodeWithText(
      "no vende, cede ni comparte tus fotos ni videos con terceros con fines comerciales o publicitarios",
      substring = true,
    ).assertIsDisplayed()
    composeRule.onNodeWithText(
      "Tras 14 días de inactividad",
      substring = true,
    ).assertIsDisplayed()
    composeRule.onNodeWithText(
      "+7 días por extensión",
      substring = true,
    ).assertIsDisplayed()

    composeRule.onNodeWithTag("terms_scroll_list")
      .performScrollToNode(hasText("7. Capacidad Legal, Legislación Chilena y Jurisdicción"))
    composeRule.onNodeWithText("7. Capacidad Legal, Legislación Chilena y Jurisdicción").assertIsDisplayed()

    composeRule.onNodeWithText(
      "Términos y Condiciones (v1.1)",
      substring = true,
    ).assertIsDisplayed()
  }

  @Test
  fun termsAcceptanceScreen_readOnlyModeDisplaysVersion11Badge() {
    composeRule.setContent {
      SafePetTheme {
        com.example.ui.screens.TermsAcceptanceScreen(
          isReadOnly = true,
          onBack = {},
        )
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithText(
      "Términos vigentes aceptados (v1.1 • Legislación de Chile)",
    ).assertIsDisplayed()
  }

  @Test
  fun publishAdoptionSheet_rendersReadableHeaderInputsAndFooterEvenWhenDarkThemeForced() {
    composeRule.setContent {
      SafePetTheme(darkTheme = true) {
        com.example.ui.screens.PublishAdoptionSheet(
          initialLocation = GeoPointData(-33.4372, -70.6506, "Santiago"),
          isGpsAcquired = true,
          isPublishing = false,
          onRequestRefreshGps = {},
          onPublish = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onDismiss = {},
        )
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithText("Dar en adopción").assertIsDisplayed()
    composeRule.onNodeWithText("Foto principal (obligatoria)").assertIsDisplayed()
    composeRule.onNodeWithTag("pick_adoption_photo_button").assertIsDisplayed()
    composeRule.onNodeWithTag("adoption_pet_name_input").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("adoption_breed_input").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("submit_adoption_button").assertIsDisplayed().assertIsEnabled()
    composeRule.onNodeWithText("Publicar en galería de adopción").assertIsDisplayed()
  }

  @Test
  fun imageModerationService_parseModerationJson_handlesApprovedRejectedAndFencedPayloads() {
    val approved = com.example.ai.ImageModerationService.parseModerationJson(
      """
      ```json
      {
        "approved": true,
        "isPetRelated": true,
        "isAppropriate": true,
        "reasonEs": "Imagen aprobada"
      }
      ```
      """.trimIndent()
    )
    org.junit.Assert.assertTrue(approved.approved)
    org.junit.Assert.assertTrue(approved.isPetRelated)
    org.junit.Assert.assertTrue(approved.isAppropriate)
    assertEquals("Imagen aprobada", approved.reasonEs)

    val rejectedNonPet = com.example.ai.ImageModerationService.parseModerationJson(
      """{"approved": true, "isPetRelated": false, "isAppropriate": true, "reasonEs": ""}"""
    )
    org.junit.Assert.assertFalse(rejectedNonPet.approved)
    org.junit.Assert.assertFalse(rejectedNonPet.isPetRelated)
    org.junit.Assert.assertTrue(rejectedNonPet.reasonEs.isNotBlank())

    val rejectedInappropriate = com.example.ai.ImageModerationService.parseModerationJson(
      """{"approved": false, "isPetRelated": true, "isAppropriate": false, "reasonEs": "Contenido comercial no permitido."}"""
    )
    org.junit.Assert.assertFalse(rejectedInappropriate.approved)
    assertEquals("Contenido comercial no permitido.", rejectedInappropriate.reasonEs)
  }

  @Test
  fun adoptionFiltersBottomSheet_includesPetTypeFilterAndFiltersCorrectly() {
    val dogPost = com.example.data.model.AdoptionPost(
      id = "a_dog",
      authorId = "u1",
      authorName = "Ana",
      petName = "Toby",
      animalType = com.example.data.model.AdoptionAnimalType.DOG.key,
      sex = com.example.data.model.PetSex.MALE.key,
      ageGroup = com.example.data.model.PetAgeGroup.YOUNG.key,
      size = com.example.data.model.PetSize.MEDIUM.key,
      description = "Perro alegre",
      status = "available",
      latitude = -33.4372,
      longitude = -70.6506,
      locationLabel = "Centro",
    )
    val catPost = dogPost.copy(
      id = "a_cat",
      petName = "Mishi",
      animalType = com.example.data.model.AdoptionAnimalType.CAT.key,
      description = "Gatita tranquila",
    )
    val otherPost = dogPost.copy(
      id = "a_other",
      petName = "Copo",
      animalType = com.example.data.model.AdoptionAnimalType.OTHER.key,
      description = "Conejito blanco",
    )

    var filters by mutableStateOf(com.example.data.model.AdoptionFilterState())
    val allItems = listOf(dogPost, catPost, otherPost)

    composeRule.setContent {
      SafePetTheme {
        com.example.ui.screens.AdoptionGalleryScreen(
          uiState = com.example.ui.viewmodel.AdoptionUiState(
            adoptionsState = com.example.ui.viewmodel.UiState.Success(allItems),
            filters = filters,
            userLocation = GeoPointData(-33.4372, -70.6506, "Santiago"),
          ),
          currentUserId = "viewer_1",
          onSelectAnimalType = { filters = filters.copy(animalType = it) },
          onUpdateFilters = { transform -> filters = transform(filters) },
          onResetFilters = { filters = com.example.data.model.AdoptionFilterState() },
          onToggleLayout = {},
          onOpenAdoptionDetail = {},
          onStartPrivateChat = {},
          onPublishAdoptionClick = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("open_adoption_filters_button").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithText("Tipo de mascota").assertIsDisplayed()
    composeRule.onNodeWithTag("adoption_sheet_filter_all").assertIsDisplayed()
    composeRule.onNodeWithTag("adoption_sheet_filter_dog").assertIsDisplayed()
    composeRule.onNodeWithTag("adoption_sheet_filter_cat").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("adoption_sheet_filter_other").assertIsDisplayed()
    composeRule.waitForIdle()

    assertEquals(com.example.data.model.AdoptionAnimalType.CAT, filters.animalType)
    composeRule.onNodeWithTag("apply_adoption_filters_button").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("adoption_card_a_cat").assertIsDisplayed()
    composeRule.onNodeWithTag("adoption_card_a_dog").assertDoesNotExist()
    composeRule.onNodeWithTag("adoption_card_a_other").assertDoesNotExist()

    // Now test OTHER ("Otros") via sheet
    composeRule.onNodeWithTag("open_adoption_filters_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("adoption_sheet_filter_other").performClick()
    composeRule.onNodeWithTag("apply_adoption_filters_button").performClick()
    composeRule.waitForIdle()

    assertEquals(com.example.data.model.AdoptionAnimalType.OTHER, filters.animalType)
    composeRule.onNodeWithTag("adoption_card_a_other").assertIsDisplayed()
    composeRule.onNodeWithTag("adoption_card_a_cat").assertDoesNotExist()
  }

  @Test
  fun privateChat_userQuickProfile_textOnlyComposer_and_blockReportDialogs_workProperly() {
    val samplePost = PetPost(
      id = "post_dm_1",
      authorId = "user_camila",
      authorName = "Camila",
      category = PostCategory.LOST.key,
      animalType = AnimalType.DOG.key,
      title = "Perrito encontrado en Providencia",
      description = "Tiene collar rojo.",
      status = "active",
      latitude = -33.4372,
      longitude = -70.6506,
      locationLabel = "Providencia",
      createdAt = Timestamp.now(),
    )
    val sampleComment = com.example.data.model.PostComment(
      id = "c_dm_1",
      postId = samplePost.id,
      authorId = "user_tomas",
      authorName = "Tomás",
      text = "Yo lo vi hace unos minutos.",
    )
    val sampleChat = com.example.data.model.DirectChat(
      id = "me_user__user_camila",
      user1Id = "me_user",
      user1Name = "Yo",
      user2Id = "user_camila",
      user2Name = "Camila",
      participantIds = listOf("me_user", "user_camila"),
      lastMessage = "Hola Camila",
      lastSenderId = "me_user",
      messageCount = 2L,
    )
    val sampleIncomingMessage = com.example.data.model.DirectMessage(
      id = "dm_msg_2",
      chatId = sampleChat.id,
      senderId = "user_camila",
      senderName = "Camila",
      participantIds = listOf("me_user", "user_camila"),
      text = "Hola, te paso la esquina exacta.",
    )

    var screenMode by mutableStateOf("post_detail")
    var quickTarget by mutableStateOf<com.example.data.model.UserQuickProfileTarget?>(null)
    var isBlocked by mutableStateOf(false)
    var showReportDialog by mutableStateOf(false)
    var reportedReason: com.example.data.model.UserReportReason? = null
    var reportedAlsoBlock: Boolean? = null
    var sentMessageText: String? = null

    composeRule.setContent {
      SafePetTheme {
        when (screenMode) {
          "post_detail" -> {
            com.example.ui.screens.PostDetailSheet(
              post = samplePost,
              currentUserId = "me_user",
              userLocation = GeoPointData(-33.4372, -70.6506, "Santiago"),
              commentsState = com.example.ui.viewmodel.UiState.Success(listOf(sampleComment)),
              isSubmittingComment = false,
              onSendComment = { _, _ -> },
              onMarkResolved = {},
              onDeletePost = {},
              onReportPost = { _, _ -> },
              onCenterOnMap = {},
              onUserClick = { uid, name ->
                quickTarget = com.example.data.model.UserQuickProfileTarget(
                  userId = uid,
                  displayName = name,
                )
              },
              onDismiss = {},
            )
          }
          "direct_chat" -> {
            com.example.ui.screens.DirectChatThreadScreen(
              chat = sampleChat,
              currentUserId = "me_user",
              messagesState = com.example.ui.viewmodel.UiState.Success(listOf(sampleIncomingMessage)),
              isSending = false,
              isBlockedByMe = isBlocked,
              isUpdatingSafety = false,
              onSendMessage = { txt, _ -> sentMessageText = txt },
              onOpenOtherProfile = {
                quickTarget = com.example.data.model.UserQuickProfileTarget(
                  userId = "user_camila",
                  displayName = "Camila",
                )
              },
              onRequestBlockUser = { isBlocked = true },
              onUnblockUser = { isBlocked = false },
              onRequestReportUser = { showReportDialog = true },
              onRequestReportMessage = { showReportDialog = true },
              onBack = {},
            )
          }
        }

        quickTarget?.let { target ->
          com.example.ui.components.UserQuickProfileDialog(
            target = target,
            isSelf = target.userId == "me_user",
            isBlocked = isBlocked,
            isOpeningChat = false,
            isUpdatingSafety = false,
            onDismiss = { quickTarget = null },
            onSendPrivateMessage = {
              quickTarget = null
              screenMode = "direct_chat"
            },
            onBlockUser = {
              quickTarget = null
              isBlocked = true
            },
            onUnblockUser = { isBlocked = false },
            onReportUser = {
              quickTarget = null
              showReportDialog = true
            },
          )
        }

        if (showReportDialog) {
          com.example.ui.components.ReportChatUserDialog(
            targetUserName = "Camila",
            messageExcerpt = sampleIncomingMessage.text,
            alreadyBlocked = isBlocked,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, _, alsoBlock ->
              reportedReason = reason
              reportedAlsoBlock = alsoBlock
              if (alsoBlock) isBlocked = true
              showReportDialog = false
            },
          )
        }
      }
    }

    composeRule.waitForIdle()
    // 1. Tapping post author name opens floating quick profile popup
    composeRule.onNodeWithTag("post_author_name_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("user_quick_profile_dialog").assertIsDisplayed()
    composeRule.onNodeWithTag("quick_profile_avatar").assertIsDisplayed()
    composeRule.onNodeWithTag("quick_profile_name").assertIsDisplayed()
    composeRule.onNodeWithTag("quick_profile_block_button").assertIsDisplayed()
    composeRule.onNodeWithTag("quick_profile_report_button").assertIsDisplayed()
    composeRule.onNodeWithTag("quick_profile_send_dm_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()

    // 2. Direct private chat opens with strictly text-only UI (no photo/video buttons)
    composeRule.onNodeWithTag("direct_chat_thread_screen").assertIsDisplayed()
    composeRule.onNodeWithTag("direct_chat_text_only_notice").assertIsDisplayed()
    composeRule.onNodeWithText("Chat solo de texto: no se permite enviar imágenes ni videos.").assertIsDisplayed()
    composeRule.onNodeWithTag("direct_chat_text_only_composer").assertIsDisplayed()
    composeRule.onNodeWithText("Subir foto", substring = true).assertDoesNotExist()
    composeRule.onNodeWithText("Adjuntar", substring = true).assertDoesNotExist()
    composeRule.onNodeWithText("Video", substring = true).assertDoesNotExist()

    // Verify sending a text message works
    composeRule.onNodeWithTag("direct_chat_message_input").assertIsDisplayed()
    composeRule.onNodeWithTag("send_direct_message_button").assertIsNotEnabled()
    composeRule.onNodeWithTag("direct_chat_message_input")
      .performTextInput("Voy en camino")
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("send_direct_message_button").assertIsEnabled().performClick()
    composeRule.waitForIdle()
    assertEquals("Voy en camino", sentMessageText)

    // 3. Report dialog exposes spam/advertising, offensive messages, sexual content, and alsoBlock
    composeRule.onNodeWithTag("chat_report_user_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("user_report_reason_spam_advertising").assertIsDisplayed()
    composeRule.onNodeWithTag("user_report_reason_offensive_messages").assertIsDisplayed()
    composeRule.onNodeWithTag("user_report_reason_sexual_content").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("confirm_report_user_button").performClick()
    composeRule.waitForIdle()

    assertEquals(com.example.data.model.UserReportReason.SEXUAL_CONTENT, reportedReason)
    assertEquals(true, reportedAlsoBlock)
    org.junit.Assert.assertTrue(isBlocked)

    // 4. Blocking hides composer and shows blocked banner + unblock button
    composeRule.onNodeWithTag("direct_chat_blocked_banner").assertIsDisplayed()
    composeRule.onNodeWithTag("chat_unblock_user_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    org.junit.Assert.assertFalse(isBlocked)
    composeRule.onNodeWithTag("direct_chat_text_only_composer").assertIsDisplayed()
  }

  @Test
  fun sendButtons_immediatelyClearFocusAndHideKeyboard_inChatsAndComments() {
    var hideCallCount = 0
    val fakeKeyboardController = object : androidx.compose.ui.platform.SoftwareKeyboardController {
      override fun show() = Unit
      override fun hide() {
        hideCallCount++
      }
    }

    val samplePost = PetPost(
      id = "post_kb_1",
      authorId = "author_1",
      authorName = "Camila",
      category = PostCategory.LOST.key,
      animalType = AnimalType.DOG.key,
      title = "Perrito en Plaza Ñuñoa",
      description = "Con collar azul.",
      status = "active",
      latitude = -33.453,
      longitude = -70.598,
      locationLabel = "Ñuñoa",
      createdAt = Timestamp.now(),
    )
    val sampleAdoption = com.example.data.model.AdoptionPost(
      id = "adopt_kb_1",
      authorId = "author_1",
      authorName = "Sofía",
      petName = "Luna",
      animalType = com.example.data.model.AdoptionAnimalType.CAT.key,
      sex = com.example.data.model.PetSex.FEMALE.key,
      ageGroup = com.example.data.model.PetAgeGroup.YOUNG.key,
      size = com.example.data.model.PetSize.SMALL.key,
      description = "Gatita tranquila.",
      status = "available",
      latitude = -33.453,
      longitude = -70.598,
      locationLabel = "Ñuñoa",
    )
    val directChat = com.example.data.model.DirectChat(
      id = "me_user__author_1",
      user1Id = "author_1",
      user1Name = "Camila",
      user2Id = "me_user",
      user2Name = "Yo",
      participantIds = listOf("author_1", "me_user"),
    )
    val adoptionChat = com.example.data.model.AdoptionChat(
      id = "adopt_kb_1_me_user",
      adoptionId = "adopt_kb_1",
      petName = "Luna",
      animalType = com.example.data.model.AdoptionAnimalType.CAT.key,
      ownerId = "author_1",
      ownerName = "Sofía",
      adopterId = "me_user",
      adopterName = "Yo",
      participantIds = listOf("author_1", "me_user"),
    )

    var mode by mutableStateOf("direct")
    composeRule.setContent {
      androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalSoftwareKeyboardController provides fakeKeyboardController,
      ) {
        SafePetTheme {
          when (mode) {
            "direct" -> com.example.ui.screens.DirectChatThreadScreen(
              chat = directChat,
              currentUserId = "me_user",
              messagesState = com.example.ui.viewmodel.UiState.Success(emptyList()),
              isSending = false,
              isBlockedByMe = false,
              isUpdatingSafety = false,
              onSendMessage = { _, _ -> },
              onOpenOtherProfile = {},
              onRequestBlockUser = {},
              onUnblockUser = {},
              onRequestReportUser = {},
              onRequestReportMessage = {},
              onBack = {},
            )
            "adoption_chat" -> com.example.ui.screens.AdoptionChatThreadScreen(
              chat = adoptionChat,
              linkedAdoption = sampleAdoption,
              currentUserId = "me_user",
              messagesState = com.example.ui.viewmodel.UiState.Success(emptyList()),
              isSending = false,
              onSendMessage = { _, _ -> },
              onBack = {},
            )
            "post_comment" -> com.example.ui.screens.PostDetailSheet(
              post = samplePost,
              currentUserId = "me_user",
              userLocation = GeoPointData(-33.453, -70.598, "Santiago"),
              commentsState = com.example.ui.viewmodel.UiState.Success(emptyList()),
              isSubmittingComment = false,
              onSendComment = { _, _ -> },
              onMarkResolved = {},
              onDeletePost = {},
              onReportPost = { _, _ -> },
              onCenterOnMap = {},
              onDismiss = {},
            )
            "adoption_comment" -> com.example.ui.screens.AdoptionDetailSheet(
              adoption = sampleAdoption,
              currentUserId = "me_user",
              userLocation = GeoPointData(-33.453, -70.598, "Santiago"),
              commentsState = com.example.ui.viewmodel.UiState.Success(emptyList()),
              isSubmittingComment = false,
              isOpeningChat = false,
              onSendComment = { _, _ -> },
              onStartPrivateChat = {},
              onMarkAsAdopted = {},
              onDeleteAdoption = {},
              onReportAdoption = { _, _ -> },
              onDismiss = {},
            )
          }
        }
      }
    }

    // 1. Direct chat
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("direct_chat_message_input").performClick().performTextInput("Hola")
    composeRule.onNodeWithTag("direct_chat_message_input").assertIsFocused()
    composeRule.onNodeWithTag("send_direct_message_button").performClick()
    composeRule.waitForIdle()
    assertEquals(1, hideCallCount)
    composeRule.onNodeWithTag("direct_chat_message_input").assertIsNotFocused()

    // 2. Adoption chat
    mode = "adoption_chat"
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("chat_message_input").performClick().performTextInput("Me interesa Luna")
    composeRule.onNodeWithTag("chat_message_input").assertIsFocused()
    composeRule.onNodeWithTag("send_chat_message_button").performClick()
    composeRule.waitForIdle()
    assertEquals(2, hideCallCount)
    composeRule.onNodeWithTag("chat_message_input").assertIsNotFocused()

    // 3. Map post comments
    mode = "post_comment"
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("comment_input").performClick().performTextInput("Lo vi recién")
    composeRule.onNodeWithTag("comment_input").assertIsFocused()
    composeRule.onNodeWithTag("send_comment_button").performClick()
    composeRule.waitForIdle()
    assertEquals(3, hideCallCount)
    composeRule.onNodeWithTag("comment_input").assertIsNotFocused()

    // 4. Adoption post comments
    mode = "adoption_comment"
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("adoption_comment_input").performClick().performTextInput("¿Está vacunada?")
    composeRule.onNodeWithTag("adoption_comment_input").assertIsFocused()
    composeRule.onNodeWithTag("send_adoption_comment_button").performClick()
    composeRule.waitForIdle()
    assertEquals(4, hideCallCount)
    composeRule.onNodeWithTag("adoption_comment_input").assertIsNotFocused()
  }

  @Test
  fun tuxedoCatSprites_spriteSheetResourceAndCellMappingAreValid() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val bmp = android.graphics.BitmapFactory.decodeResource(ctx.resources, com.example.R.drawable.cat_companion_sheet)
    org.junit.Assert.assertNotNull(bmp)
    assertEquals(0, bmp.width % com.example.ui.components.TuxedoCatSprites.SHEET_COLS)
    assertEquals(0, bmp.height % com.example.ui.components.TuxedoCatSprites.SHEET_ROWS)
    assertEquals(7, com.example.ui.components.TuxedoCatSprites.SHEET_ROWS)

    // Walking: 6 frames on row 0
    for (tick in 0 until 6) {
      val cell = com.example.ui.components.TuxedoCatSprites.cellFor(
        com.example.ui.components.TuxedoCatAction.WALKING,
        tick,
      )
      assertEquals(0, cell.row)
      assertEquals(tick, cell.col)
    }

    // Jumping: 6 progressive frames on row 1
    val jumpCols = listOf(0.05f, 0.25f, 0.45f, 0.65f, 0.85f, 0.96f).map { prog ->
      com.example.ui.components.TuxedoCatSprites.cellFor(
        com.example.ui.components.TuxedoCatAction.JUMPING,
        tick = 0,
        jumpProgress = prog,
      )
    }
    assertEquals(listOf(0, 1, 2, 3, 4, 5), jumpCols.map { it.col })
    org.junit.Assert.assertTrue(jumpCols.all { it.row == 1 })

    // Sleeping: fixed 3 consistent left-facing frames on row 2
    val sleepCols = listOf(0, 4, 8, 12).map { t ->
      com.example.ui.components.TuxedoCatSprites.cellFor(
        com.example.ui.components.TuxedoCatAction.SLEEPING,
        tick = t,
      )
    }
    assertEquals(listOf(0, 1, 2, 0), sleepCols.map { it.col })
    org.junit.Assert.assertTrue(sleepCols.all { it.row == 2 })

    // Petted: 6 frames on row 3
    for (tick in 0 until 6) {
      val cell = com.example.ui.components.TuxedoCatSprites.cellFor(
        com.example.ui.components.TuxedoCatAction.PETTED_HAPPY,
        tick,
      )
      assertEquals(3, cell.row)
      assertEquals(tick, cell.col)
    }

    // Grabbed: 6 dangling scruff-held frames on row 4
    for (tick in 0 until 6) {
      val cell = com.example.ui.components.TuxedoCatSprites.cellFor(
        com.example.ui.components.TuxedoCatAction.GRABBED,
        tick,
      )
      assertEquals(4, cell.row)
      assertEquals(tick, cell.col)
    }

    // Falling uses frame 0 of row 5; Landing uses frames 1..5 of row 5
    val fallCell = com.example.ui.components.TuxedoCatSprites.cellFor(
      com.example.ui.components.TuxedoCatAction.FALLING,
      tick = 3,
    )
    assertEquals(5, fallCell.row)
    assertEquals(0, fallCell.col)

    for (landCol in 1..5) {
      val landCell = com.example.ui.components.TuxedoCatSprites.cellFor(
        com.example.ui.components.TuxedoCatAction.LANDING,
        tick = 0,
        landingCol = landCol,
      )
      assertEquals(5, landCell.row)
      assertEquals(landCol, landCell.col)
    }

    // Grooming: 6 licking & face-washing frames on row 6
    for (groomCol in 0..5) {
      val groomCell = com.example.ui.components.TuxedoCatSprites.cellFor(
        com.example.ui.components.TuxedoCatAction.GROOMING,
        tick = 0,
        groomingCol = groomCol,
      )
      assertEquals(6, groomCell.row)
      assertEquals(groomCol, groomCell.col)
    }
  }

  @Test
  fun tuxedoCatOverlaySlot_rendersDualLayersAndShowsHeartsWhenPetted() {
    var behindUx by mutableStateOf(false)
    var xFraction by mutableStateOf(0.16f)
    lateinit var controller: com.example.ui.components.TuxedoCatController

    composeRule.setContent {
      SafePetTheme {
        controller = androidx.compose.runtime.remember(behindUx, xFraction) {
          com.example.ui.components.TuxedoCatController(
            initialAction = com.example.ui.components.TuxedoCatAction.SLEEPING,
            initialXFraction = xFraction,
            initialBehindUx = behindUx,
          )
        }
        androidx.compose.foundation.layout.Box {
          com.example.ui.components.TuxedoCatOverlaySlot(
            controller = controller,
            layer = com.example.ui.components.TuxedoCatLayer.BEHIND_UX,
          )
          com.example.ui.components.TuxedoCatOverlaySlot(
            controller = controller,
            layer = com.example.ui.components.TuxedoCatLayer.ON_TOP_UX,
          )
        }
      }
    }

    composeRule.waitForIdle()
    assertEquals(com.example.ui.components.TuxedoCatAction.SLEEPING, controller.action)
    assertEquals(0, controller.heartBurstNonce)

    // Petting the cat triggers happy state + floating hearts burst
    composeRule.onNodeWithTag("tuxedo_cat_companion").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    assertEquals(com.example.ui.components.TuxedoCatAction.PETTED_HAPPY, controller.action)
    org.junit.Assert.assertTrue(controller.isPetted)
    assertEquals(1, controller.heartBurstNonce)

    // When crossing behind the centered Publish button, touch capture is disabled so navigation is never blocked
    behindUx = true
    xFraction = 0.50f
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("tuxedo_cat_companion").assertDoesNotExist()
    composeRule.onNodeWithTag("tuxedo_cat_companion_behind").assertIsDisplayed()
  }

  @Test
  fun tuxedoCatOverlaySlot_dragGrabFallAndLandingTransitionsWorkProperly() {
    val controller = com.example.ui.components.TuxedoCatController(
      initialAction = com.example.ui.components.TuxedoCatAction.SLEEPING,
      initialXFraction = 0.16f,
      initialBehindUx = false,
    )

    composeRule.setContent {
      SafePetTheme {
        com.example.ui.components.TuxedoCatBehaviorEffect(
          controller = controller,
          enabled = true,
        )
        androidx.compose.foundation.layout.Box(
          modifier = androidx.compose.ui.Modifier.size(width = 400.dp, height = 500.dp),
        ) {
          com.example.ui.components.TuxedoCatOverlaySlot(
            controller = controller,
            layer = com.example.ui.components.TuxedoCatLayer.BEHIND_UX,
            modifier = androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomCenter),
          )
          com.example.ui.components.TuxedoCatOverlaySlot(
            controller = controller,
            layer = com.example.ui.components.TuxedoCatLayer.ON_TOP_UX,
            modifier = androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomCenter),
          )
        }
      }
    }

    composeRule.waitForIdle()
    // Drag upwards by 160px without releasing yet -> should enter GRABBED state and lift off bar
    composeRule.onNodeWithTag("tuxedo_cat_companion").performTouchInput {
      down(center)
      moveBy(androidx.compose.ui.geometry.Offset(36f, -160f))
    }
    composeRule.waitForIdle()
    assertEquals(com.example.ui.components.TuxedoCatAction.GRABBED, controller.action)
    org.junit.Assert.assertTrue(controller.isDragging)
    org.junit.Assert.assertTrue(controller.yOffsetDpAnim.value < -30f)

    // Release -> transitions into FALLING, then LANDING, and settles back onto bar (y == 0)
    composeRule.onNodeWithTag("tuxedo_cat_companion").performTouchInput {
      up()
    }
    composeRule.waitUntil(timeoutMillis = 5_000) {
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      !controller.isDragging &&
        controller.yOffsetDpAnim.value == 0f &&
        (controller.action == com.example.ui.components.TuxedoCatAction.LANDING ||
          controller.action == com.example.ui.components.TuxedoCatAction.SITTING ||
          controller.action == com.example.ui.components.TuxedoCatAction.SLEEPING)
    }
    org.junit.Assert.assertFalse(controller.isDragging)
    assertEquals(0f, controller.yOffsetDpAnim.value, 0.5f)
  }

  @Test
  fun tuxedoCatOverlaySlot_hiddenOffscreenAndBehindPeekVisibilityTest() {
    var actionState by mutableStateOf(com.example.ui.components.TuxedoCatAction.PEEKING)
    var behindUx by mutableStateOf(true)
    var xFraction by mutableStateOf(0.16f)

    lateinit var controller: com.example.ui.components.TuxedoCatController

    composeRule.setContent {
      SafePetTheme {
        controller = androidx.compose.runtime.remember(actionState, behindUx, xFraction) {
          com.example.ui.components.TuxedoCatController(
            initialAction = actionState,
            initialXFraction = xFraction,
            initialBehindUx = behindUx,
          )
        }
        androidx.compose.foundation.layout.Box {
          com.example.ui.components.TuxedoCatOverlaySlot(
            controller = controller,
            layer = com.example.ui.components.TuxedoCatLayer.BEHIND_UX,
          )
          com.example.ui.components.TuxedoCatOverlaySlot(
            controller = controller,
            layer = com.example.ui.components.TuxedoCatLayer.ON_TOP_UX,
          )
        }
      }
    }

    composeRule.waitForIdle()
    // Behind-bar peek stays gently tucked at 5dp so head/ears remain visible above the bar
    assertEquals(5f, controller.yOffsetDpAnim.value, 0.1f)
    composeRule.onNodeWithTag("tuxedo_cat_companion").assertIsDisplayed()
    composeRule.onNodeWithTag("tuxedo_cat_companion_behind").assertIsDisplayed()

    // While leaping past screen edge during cartoon edge-wrap, touch hitbox stays off
    behindUx = false
    actionState = com.example.ui.components.TuxedoCatAction.JUMPING
    xFraction = 1.24f
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("tuxedo_cat_companion").assertDoesNotExist()
    assertEquals(1, composeRule.onAllNodesWithTag("tuxedo_cat_companion_behind").fetchSemanticsNodes().size)

    // While hidden offscreen during 30s break, neither sprite nor touch node renders
    actionState = com.example.ui.components.TuxedoCatAction.HIDDEN_OFFSCREEN
    xFraction = 0.16f
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("tuxedo_cat_companion").assertDoesNotExist()
    composeRule.onNodeWithTag("tuxedo_cat_companion_behind").assertDoesNotExist()
  }

  @Test
  fun tuxedoCatController_autonomousLandingDoesNotBlockLoopAndReleaseCleansUpDropState() {
    val controller = com.example.ui.components.TuxedoCatController(
      initialAction = com.example.ui.components.TuxedoCatAction.LANDING,
      initialXFraction = 0.14f,
      initialBehindUx = false,
    )
    // Autonomous edge-wrap / comeback LANDING must never mark the controller busy with user
    org.junit.Assert.assertFalse(controller.isBusyWithUser)

    // Petting remains responsive during autonomous LANDING
    controller.petCat()
    assertEquals(com.example.ui.components.TuxedoCatAction.PETTED_HAPPY, controller.action)
    org.junit.Assert.assertTrue(controller.isBusyWithUser)

    // Grabbing overrides pet state cleanly, and releasing activates user drop until settled
    controller.startGrab()
    assertEquals(com.example.ui.components.TuxedoCatAction.GRABBED, controller.action)
    org.junit.Assert.assertTrue(controller.isDragging)
    org.junit.Assert.assertFalse(controller.isUserDropActive)
    org.junit.Assert.assertTrue(controller.isBusyWithUser)

    controller.releaseFromGrab()
    assertEquals(com.example.ui.components.TuxedoCatAction.FALLING, controller.action)
    org.junit.Assert.assertFalse(controller.isDragging)
    org.junit.Assert.assertTrue(controller.isUserDropActive)
    org.junit.Assert.assertTrue(controller.isBusyWithUser)
  }

  @Test
  fun tuxedoCatController_groomingDoesNotBlockLoopAndSupportsPetOrGrab() {
    val controller = com.example.ui.components.TuxedoCatController(
      initialAction = com.example.ui.components.TuxedoCatAction.GROOMING,
      initialXFraction = 0.27f,
      initialBehindUx = false,
    )
    org.junit.Assert.assertFalse(controller.isBusyWithUser)

    controller.petCat()
    assertEquals(com.example.ui.components.TuxedoCatAction.PETTED_HAPPY, controller.action)
    org.junit.Assert.assertTrue(controller.isBusyWithUser)

    val grabController = com.example.ui.components.TuxedoCatController(
      initialAction = com.example.ui.components.TuxedoCatAction.GROOMING,
      initialXFraction = 0.73f,
      initialBehindUx = false,
    )
    grabController.startGrab()
    assertEquals(com.example.ui.components.TuxedoCatAction.GRABBED, grabController.action)
    org.junit.Assert.assertTrue(grabController.isBusyWithUser)
  }

  @Test
  fun safePetCommunityMap_usesCloserDefaultZoomAndSolidPinsWithoutTransparentGaps() {
    assertEquals(16.5, DEFAULT_COMMUNITY_MAP_ZOOM, 0.01)

    val lostSpec = solidPinSpecFor(PostCategory.LOST, isResolved = false)
    assertEquals(0xFFE53935.toInt(), lostSpec.fillColorInt)
    assertEquals(0xFFFFFFFF.toInt(), lostSpec.symbolColorInt)
    assertEquals(PinSymbolKind.PAW, lostSpec.symbolKind)

    val foundSpec = solidPinSpecFor(PostCategory.FOUND, isResolved = false)
    assertEquals(0xFF2E9E5B.toInt(), foundSpec.fillColorInt)
    assertEquals(0xFFFFFFFF.toInt(), foundSpec.symbolColorInt)
    assertEquals(PinSymbolKind.PAW, foundSpec.symbolKind)

    val abuseSpec = solidPinSpecFor(PostCategory.ABUSE, isResolved = false)
    assertEquals(0xFFFF7A1A.toInt(), abuseSpec.fillColorInt)
    assertEquals(0xFF141110.toInt(), abuseSpec.symbolColorInt)
    assertEquals(PinSymbolKind.EXCLAMATION, abuseSpec.symbolKind)

    val resolvedSpec = solidPinSpecFor(PostCategory.LOST, isResolved = true)
    assertEquals(0xFF8A74B8.toInt(), resolvedSpec.fillColorInt)
    assertEquals(0xFFFFFFFF.toInt(), resolvedSpec.symbolColorInt)
    assertEquals(PinSymbolKind.CHECK, resolvedSpec.symbolKind)

    // Verify rendered ARGB_8888 pin bitmaps have valid non-zero teardrop dimensions and larger selected scale
    listOf(
      PostCategory.LOST to false,
      PostCategory.FOUND to false,
      PostCategory.ABUSE to false,
      PostCategory.LOST to true,
    ).forEach { (category, resolved) ->
      val normalBmp = createSolidCategoryPinBitmap(
        density = 2f,
        category = category,
        isResolved = resolved,
        isSelected = false,
      )
      val selectedBmp = createSolidCategoryPinBitmap(
        density = 2f,
        category = category,
        isResolved = resolved,
        isSelected = true,
      )
      org.junit.Assert.assertTrue(normalBmp.width > 0 && normalBmp.height > normalBmp.width)
      org.junit.Assert.assertTrue(selectedBmp.width > normalBmp.width)
      org.junit.Assert.assertTrue(selectedBmp.height > normalBmp.height)
      assertEquals(android.graphics.Bitmap.Config.ARGB_8888, normalBmp.config)
    }
  }

  @Test
  fun dogCompanionSprites_spriteSheetResourceAnd10RowMappingAreValid() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val bmp = android.graphics.BitmapFactory.decodeResource(ctx.resources, com.example.R.drawable.dog_companion_sheet)
    org.junit.Assert.assertNotNull(bmp)
    assertEquals(0, bmp.width % com.example.ui.components.DogCompanionSprites.SHEET_COLS)
    assertEquals(0, bmp.height % com.example.ui.components.DogCompanionSprites.SHEET_ROWS)
    assertEquals(10, com.example.ui.components.DogCompanionSprites.SHEET_ROWS)

    // Row 0: Running (used for bounding leaps/jumps)
    val jumpCols = listOf(0.05f, 0.25f, 0.45f, 0.60f, 0.78f, 0.96f).map { p ->
      com.example.ui.components.DogCompanionSprites.cellFor(
        com.example.ui.components.TuxedoCatAction.JUMPING,
        tick = 0,
        jumpProgress = p,
      )
    }
    assertEquals(listOf(0, 1, 2, 3, 4, 5), jumpCols.map { it.col })
    org.junit.Assert.assertTrue(jumpCols.all { it.row == 0 })

    // Row 1: Walking
    for (tick in 0 until 6) {
      val cell = com.example.ui.components.DogCompanionSprites.cellFor(
        com.example.ui.components.TuxedoCatAction.WALKING,
        tick = tick,
      )
      assertEquals(1, cell.row)
      assertEquals(tick, cell.col)
    }

    // Row 2: Standing & tail wagging (petted & behind-bar peek)
    for (tick in 0 until 5) {
      val wagCell = com.example.ui.components.DogCompanionSprites.cellFor(
        com.example.ui.components.TuxedoCatAction.PETTED_HAPPY,
        tick = tick,
      )
      assertEquals(2, wagCell.row)
      assertEquals(tick, wagCell.col)
    }

    // Row 3: Sitting
    val sitCell = com.example.ui.components.DogCompanionSprites.cellFor(
      com.example.ui.components.TuxedoCatAction.SITTING,
      tick = 4,
    )
    assertEquals(3, sitCell.row)
    assertEquals(3, sitCell.col)

    // Row 4: Laying down (0..3) & Sleeping (4..5)
    for (col in 0..3) {
      val layCell = com.example.ui.components.DogCompanionSprites.cellFor(
        com.example.ui.components.TuxedoCatAction.LAYING_DOWN,
        tick = 0,
        specialCol = col,
      )
      assertEquals(4, layCell.row)
      assertEquals(col, layCell.col)
    }
    val sleepCellA = com.example.ui.components.DogCompanionSprites.cellFor(
      com.example.ui.components.TuxedoCatAction.SLEEPING,
      tick = 0,
    )
    val sleepCellB = com.example.ui.components.DogCompanionSprites.cellFor(
      com.example.ui.components.TuxedoCatAction.SLEEPING,
      tick = 5,
    )
    assertEquals(4, sleepCellA.row)
    assertEquals(4, sleepCellA.col)
    assertEquals(4, sleepCellB.row)
    assertEquals(5, sleepCellB.col)

    // Row 5: Scratching (0..4)
    for (col in 0..4) {
      val scratchCell = com.example.ui.components.DogCompanionSprites.cellFor(
        com.example.ui.components.TuxedoCatAction.SCRATCHING,
        tick = 0,
        specialCol = col,
      )
      assertEquals(5, scratchCell.row)
      assertEquals(col, scratchCell.col)
    }

    // Row 6: Digging up bone (0..5)
    for (col in 0..5) {
      val digCell = com.example.ui.components.DogCompanionSprites.cellFor(
        com.example.ui.components.TuxedoCatAction.DIGGING_BONE,
        tick = 0,
        specialCol = col,
      )
      assertEquals(6, digCell.row)
      assertEquals(col, digCell.col)
    }

    // Row 7: Grabbed / lifted dangling frames (1..3)
    val grabCell = com.example.ui.components.DogCompanionSprites.cellFor(
      com.example.ui.components.TuxedoCatAction.GRABBED,
      tick = 0,
    )
    assertEquals(7, grabCell.row)
    org.junit.Assert.assertTrue(grabCell.col in 1..3)

    // Row 8: Balloon float falling (0..5)
    for (tick in 0 until 6) {
      val balloonCell = com.example.ui.components.DogCompanionSprites.cellFor(
        com.example.ui.components.TuxedoCatAction.FALLING,
        tick = tick,
      )
      assertEquals(8, balloonCell.row)
      assertEquals(tick, balloonCell.col)
    }

    // Row 9: POP & landing (0..5)
    for (col in 0..5) {
      val popCell = com.example.ui.components.DogCompanionSprites.cellFor(
        com.example.ui.components.TuxedoCatAction.LANDING,
        tick = 0,
        landingCol = col,
      )
      assertEquals(9, popCell.row)
      assertEquals(col, popCell.col)
    }
  }

  @Test
  fun profileSheet_companionSelectorPersistsSelection() = runTest {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    com.example.util.CompanionPreferences.setCompanionPet(ctx, com.example.util.CompanionPet.CAT)

    var chosen by mutableStateOf(com.example.util.CompanionPet.CAT)
    composeRule.setContent {
      SafePetTheme {
        com.example.ui.screens.ProfileSheet(
          currentUserId = "u1",
          userEmail = "test@example.com",
          userProfile = null,
          allPosts = emptyList(),
          onSaveProfile = { _, _ -> },
          onSelectPost = {},
          onSignOut = {},
          onDismiss = {},
          selectedCompanion = chosen,
          onSelectCompanion = { next -> chosen = next },
        )
      }
    }

    composeRule.onNodeWithTag("profile_lazy_column")
      .performScrollToNode(androidx.compose.ui.test.hasTestTag("companion_selector_card"))
    composeRule.onNodeWithTag("companion_selector_card").assertIsDisplayed()
    composeRule.onNodeWithTag("companion_option_cat").assertIsDisplayed()
    composeRule.onNodeWithTag("companion_option_dog").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    assertEquals(com.example.util.CompanionPet.DOG, chosen)

    composeRule.onNodeWithTag("companion_option_none").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    assertEquals(com.example.util.CompanionPet.NONE, chosen)

    com.example.util.CompanionPreferences.setCompanionPet(ctx, com.example.util.CompanionPet.DOG)
    assertEquals(
      com.example.util.CompanionPet.DOG,
      com.example.util.CompanionPreferences.getCompanionPet(ctx),
    )
  }

  @Test
  fun dogCompanionOverlay_dragBalloonFallAndPopLandingWork() {
    val controller = com.example.ui.components.TuxedoCatController(
      initialAction = com.example.ui.components.TuxedoCatAction.SLEEPING,
      initialXFraction = 0.16f,
      initialBehindUx = false,
    )

    composeRule.setContent {
      SafePetTheme {
        com.example.ui.components.TuxedoCatBehaviorEffect(
          controller = controller,
          enabled = true,
          pet = com.example.util.CompanionPet.DOG,
        )
        androidx.compose.foundation.layout.Box(
          modifier = androidx.compose.ui.Modifier.size(width = 400.dp, height = 500.dp),
        ) {
          com.example.ui.components.TuxedoCatOverlaySlot(
            controller = controller,
            layer = com.example.ui.components.TuxedoCatLayer.ON_TOP_UX,
            pet = com.example.util.CompanionPet.DOG,
          )
        }
      }
    }
    composeRule.waitForIdle()

    // Ensure sprite Canvas is unconstrained at exact 62x74 dp (186:222) aspect ratio while hitbox stays 62x50 dp
    val canvasNode = composeRule.onNodeWithTag("companion_sprite_canvas").fetchSemanticsNode()
    val hitboxNode = composeRule.onNodeWithTag("tuxedo_cat_companion").fetchSemanticsNode()
    val canvasAspect = canvasNode.boundsInRoot.width / canvasNode.boundsInRoot.height
    assertEquals(186f / 222f, canvasAspect, 0.01f)
    assertEquals(canvasNode.boundsInRoot.width, hitboxNode.boundsInRoot.width, 1f)
    assertEquals(50f / 74f, hitboxNode.boundsInRoot.height / canvasNode.boundsInRoot.height, 0.02f)

    // Drag puppy up -> release -> balloon FALLING -> POP LANDING -> settles cleanly at y == 0
    composeRule.onNodeWithTag("tuxedo_cat_companion").performTouchInput {
      down(center)
      moveBy(androidx.compose.ui.geometry.Offset(24f, -150f))
    }
    composeRule.waitForIdle()
    assertEquals(com.example.ui.components.TuxedoCatAction.GRABBED, controller.action)

    composeRule.onNodeWithTag("tuxedo_cat_companion").performTouchInput {
      up()
    }
    composeRule.waitUntil(timeoutMillis = 6_000) {
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      !controller.isDragging &&
        !controller.isUserDropActive &&
        controller.yOffsetDpAnim.value == 0f
    }
    assertEquals(0f, controller.yOffsetDpAnim.value, 0.5f)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w360dp-h800dp-mdpi")
  fun mapBottomOverlayControls_matchesMockupLayoutAndCompactCountOnNarrowWidth() {
    var scanClicks = 0
    var gpsClicks = 0

    composeRule.setContent {
      SafePetTheme {
        androidx.compose.foundation.layout.Box(
          modifier = androidx.compose.ui.Modifier.size(width = 360.dp, height = 240.dp),
        ) {
          com.example.ui.screens.MapBottomOverlayControls(
            activeCount = 4,
            onScanPosterClick = { scanClicks++ },
            onRecenterGpsClick = { gpsClicks++ },
          )
        }
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithText("4 activas").assertIsDisplayed()
    val countBounds = composeRule.onNodeWithTag("active_posts_count_pill").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
    val scanBounds = composeRule.onNodeWithTag("scan_poster_map_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
    val gpsBounds = composeRule.onNodeWithTag("recenter_gps_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot

    // Same horizontal row, non-overlapping: count pill on the left, scan button on the right
    org.junit.Assert.assertTrue(
      "Expected count pill right (${countBounds.right}) <= scan button left (${scanBounds.left})",
      countBounds.right <= scanBounds.left + 1f,
    )
    org.junit.Assert.assertTrue(
      "Expected count pill and scan button on the same row (centerY diff=${kotlin.math.abs(countBounds.center.y - scanBounds.center.y)})",
      kotlin.math.abs(countBounds.center.y - scanBounds.center.y) < 12f,
    )
    // Circular GPS FAB floats directly above the right-aligned scan button
    org.junit.Assert.assertTrue(
      "Expected GPS FAB bottom (${gpsBounds.bottom}) <= scan button top (${scanBounds.top})",
      gpsBounds.bottom <= scanBounds.top + 1f,
    )
    org.junit.Assert.assertTrue(
      "Expected GPS FAB aligned to the right above scan button (gps.center.x=${gpsBounds.center.x}, count.right=${countBounds.right})",
      gpsBounds.center.x > countBounds.right,
    )

    composeRule.onNodeWithTag("scan_poster_map_button").performClick()
    composeRule.onNodeWithTag("recenter_gps_button").performClick()
    composeRule.waitForIdle()
    assertEquals(1, scanClicks)
    assertEquals(1, gpsClicks)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w600dp-h800dp-mdpi")
  fun mapBottomOverlayControls_usesFullLabelOnWideWidth() {
    composeRule.setContent {
      SafePetTheme {
        androidx.compose.foundation.layout.Box(
          modifier = androidx.compose.ui.Modifier.size(width = 480.dp, height = 240.dp),
        ) {
          com.example.ui.screens.MapBottomOverlayControls(
            activeCount = 4,
            onScanPosterClick = {},
            onRecenterGpsClick = {},
          )
        }
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithText("4 publicaciones activas").assertIsDisplayed()
    composeRule.onNodeWithTag("scan_poster_map_button").assertIsDisplayed()
    composeRule.onNodeWithTag("recenter_gps_button").assertIsDisplayed()
  }

  @Test
  @Config(sdk = [36], qualifiers = "w360dp-h800dp-mdpi")
  fun mapBottomOverlayControls_usesSingularCompactLabelForOnePost() {
    composeRule.setContent {
      SafePetTheme {
        androidx.compose.foundation.layout.Box(
          modifier = androidx.compose.ui.Modifier.size(width = 360.dp, height = 240.dp),
        ) {
          com.example.ui.screens.MapBottomOverlayControls(
            activeCount = 1,
            onScanPosterClick = {},
            onRecenterGpsClick = {},
          )
        }
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithText("1 activa").assertIsDisplayed()
  }

  @Test
  fun profileSheet_hidesRemovedLogoSelectorOption() {
    composeRule.setContent {
      SafePetTheme {
        com.example.ui.screens.ProfileSheet(
          currentUserId = "user_logo_check",
          userEmail = "vecino@safepet.cl",
          userProfile = null,
          allPosts = emptyList(),
          onSaveProfile = { _, _ -> },
          onSelectPost = {},
          onSignOut = {},
          onDismiss = {},
        )
      }
    }
    composeRule.waitForIdle()

    org.junit.Assert.assertTrue(
      composeRule.onAllNodesWithTag("logo_selector_card").fetchSemanticsNodes().isEmpty(),
    )
    org.junit.Assert.assertTrue(
      composeRule.onAllNodesWithText("Logo del mapa (prueba)").fetchSemanticsNodes().isEmpty(),
    )
    composeRule.onNodeWithTag("profile_lazy_column")
      .performScrollToNode(androidx.compose.ui.test.hasTestTag("companion_selector_card"))
    composeRule.onNodeWithTag("companion_selector_card").assertIsDisplayed()
  }

  @Test
  fun publishAndEditFlows_rotateNewAndExistingImages90DegreesAndPersistRotatedOutput() {
    val landscapeBmp = android.graphics.Bitmap.createBitmap(160, 80, android.graphics.Bitmap.Config.ARGB_8888).apply {
      eraseColor(android.graphics.Color.rgb(214, 108, 68))
    }
    val pngBytes = java.io.ByteArrayOutputStream()
    landscapeBmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, pngBytes)
    val landscapeBase64 = android.util.Base64.encodeToString(pngBytes.toByteArray(), android.util.Base64.NO_WRAP)

    val draftMedia = com.example.util.PreparedMedia.Image(
      base64 = landscapeBase64,
      previewBitmap = landscapeBmp,
    )
    val scannedDraft = com.example.ai.ScannedPostDraft(
      category = PostCategory.LOST,
      animalType = AnimalType.DOG,
      title = "Perrito de lado",
      description = "Foto tomada de costado, probando rotación.",
      locationGeo = GeoPointData(-33.4372, -70.6506, "Santiago"),
      isManualLocation = false,
      media = draftMedia,
    )
    val existingPost = PetPost(
      id = "post_rotate_1",
      authorId = "author_rotate",
      category = PostCategory.LOST.key,
      animalType = AnimalType.DOG.key,
      title = "Aviso con foto existente",
      description = "Publicación existente con foto lateral.",
      latitude = -33.4372,
      longitude = -70.6506,
      locationLabel = "Santiago",
      mediaType = "image",
      mediaBase64 = landscapeBase64,
    )
    val existingAdoption = com.example.data.model.AdoptionPost(
      id = "adopt_rotate_1",
      authorId = "author_rotate",
      petName = "Toby",
      animalType = com.example.data.model.AdoptionAnimalType.DOG.key,
      description = "Perrito con foto girada para editar.",
      latitude = -33.4372,
      longitude = -70.6506,
      locationLabel = "Santiago",
      photoBase64 = landscapeBase64,
    )

    var publishedNewPostMedia: com.example.util.PreparedMedia.Image? = null
    var savedEditPostBase64: String? = null
    var savedEditAdoptionBase64: String? = null
    var mode by mutableStateOf("new_post")

    composeRule.setContent {
      SafePetTheme {
        when (mode) {
          "new_post" -> {
            com.example.ui.screens.PublishPostSheet(
              initialLocation = GeoPointData(-33.4372, -70.6506, "Santiago"),
              isGpsAcquired = true,
              isPublishing = false,
              initialDraft = scannedDraft,
              onRequestRefreshGps = {},
              onPublish = { _, _, _, _, _, _, _, _, media ->
                publishedNewPostMedia = media as? com.example.util.PreparedMedia.Image
              },
              onDismiss = {},
            )
          }
          "edit_post" -> {
            com.example.ui.screens.PublishPostSheet(
              initialLocation = GeoPointData(-33.4372, -70.6506, "Santiago"),
              isGpsAcquired = false,
              isPublishing = false,
              editingPost = existingPost,
              onRequestRefreshGps = {},
              onPublish = { _, _, _, _, _, _, _, _, _ -> },
              onSaveEdit = { _, _, _, _, _, _, _, _, _, _, _, mediaBase64, _ ->
                savedEditPostBase64 = mediaBase64
              },
              onDismiss = {},
            )
          }
          "edit_adoption" -> {
            com.example.ui.screens.PublishAdoptionSheet(
              initialLocation = GeoPointData(-33.4372, -70.6506, "Santiago"),
              isGpsAcquired = false,
              isPublishing = false,
              editingAdoption = existingAdoption,
              onRequestRefreshGps = {},
              onPublish = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
              onSaveEdit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, photoBase64 ->
                savedEditAdoptionBase64 = photoBase64
              },
              onDismiss = {},
            )
          }
        }
      }
    }

    // 1. New post: rotate uploaded image 90 degrees and publish
    composeRule.waitUntil(timeoutMillis = 5_000) {
      composeRule.onAllNodesWithTag("rotate_post_media_button").fetchSemanticsNodes().isNotEmpty()
    }
    composeRule.onNodeWithTag("rotate_post_media_button").performScrollTo().assertIsDisplayed().performClick()
    composeRule.waitUntil(timeoutMillis = 5_000) {
      composeRule.onAllNodesWithText("Foto rotada 90° y optimizada (WebP, máx. 720 px).").fetchSemanticsNodes().isNotEmpty()
    }
    composeRule.onNodeWithTag("submit_publish_button").performClick()
    composeRule.waitForIdle()
    org.junit.Assert.assertNotNull(publishedNewPostMedia)
    assertEquals(80, publishedNewPostMedia!!.previewBitmap.width)
    assertEquals(160, publishedNewPostMedia!!.previewBitmap.height)

    // 2. Edit post: decode existing image, rotate 90 degrees, save edit
    mode = "edit_post"
    composeRule.waitUntil(timeoutMillis = 5_000) {
      composeRule.onAllNodesWithTag("rotate_post_media_button").fetchSemanticsNodes().isNotEmpty()
    }
    composeRule.onNodeWithTag("rotate_post_media_button").performScrollTo().assertIsDisplayed().performClick()
    composeRule.waitUntil(timeoutMillis = 5_000) {
      composeRule.onAllNodesWithText("Foto rotada 90° y optimizada (WebP, máx. 720 px).").fetchSemanticsNodes().isNotEmpty()
    }
    composeRule.onNodeWithTag("submit_publish_button").performClick()
    composeRule.waitForIdle()
    val decodedPostEdit = com.example.util.MediaHelper.decodeBase64Bitmap(savedEditPostBase64)
    org.junit.Assert.assertNotNull(decodedPostEdit)
    assertEquals(80, decodedPostEdit!!.width)
    assertEquals(160, decodedPostEdit.height)

    // 3. Edit adoption: decode existing photo, rotate 90 degrees, save edit
    mode = "edit_adoption"
    composeRule.waitUntil(timeoutMillis = 5_000) {
      composeRule.onAllNodesWithTag("rotate_adoption_photo_button").fetchSemanticsNodes().isNotEmpty()
    }
    composeRule.onNodeWithTag("rotate_adoption_photo_button").performScrollTo().assertIsDisplayed().performClick()
    composeRule.waitUntil(timeoutMillis = 5_000) {
      composeRule.onAllNodesWithText("Foto optimizada (WebP, máx. 720 px) y verificada por IA.").fetchSemanticsNodes().isNotEmpty()
    }
    composeRule.onNodeWithTag("submit_adoption_button").performClick()
    composeRule.waitForIdle()
    val decodedAdoptionEdit = com.example.util.MediaHelper.decodeBase64Bitmap(savedEditAdoptionBase64)
    org.junit.Assert.assertNotNull(decodedAdoptionEdit)
    assertEquals(80, decodedAdoptionEdit!!.width)
    assertEquals(160, decodedAdoptionEdit.height)
  }
}
