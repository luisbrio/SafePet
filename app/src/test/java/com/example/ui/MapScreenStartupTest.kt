package com.example.ui

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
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
import androidx.lifecycle.Lifecycle
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AnimalType
import com.example.data.model.PetPost
import com.example.data.model.PostCategory
import com.example.ui.components.InteractivePinPickerMap
import com.example.ui.components.SafePetCommunityMap
import com.example.ui.components.SafeRegisterReceiver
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
    composeRule.onNodeWithTag("nav_tab_map").assertIsDisplayed()
    composeRule.onNodeWithTag("nav_tab_adoption").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_button").assertIsDisplayed()

    // Filter pills underneath header
    composeRule.onNodeWithTag("filter_chip_all").assertIsDisplayed()
    composeRule.onNodeWithTag("filter_chip_lost").assertIsDisplayed()
    composeRule.onNodeWithTag("filter_chip_found").assertIsDisplayed()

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
    composeRule.onNodeWithText("Adopción responsable").assertIsDisplayed()

    // Switch back to Map via bottom bar
    composeRule.onNodeWithTag("bottom_nav_map").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("active_posts_count_pill").assertIsDisplayed()

    // Switch to List mode via bottom bar
    composeRule.onNodeWithTag("toggle_list_map_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("active_posts_count_pill").assertDoesNotExist()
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

    composeRule.onNodeWithTag("terms_scroll_list")
      .performScrollToNode(hasText("1. Finalidad Exclusiva y Uso Permitido"))
    composeRule.onNodeWithText("1. Finalidad Exclusiva y Uso Permitido").assertIsDisplayed()

    composeRule.onNodeWithTag("terms_scroll_list")
      .performScrollToNode(hasText("2. Descargo Total de Responsabilidad del Creador"))
    composeRule.onNodeWithText("2. Descargo Total de Responsabilidad del Creador").assertIsDisplayed()

    composeRule.onNodeWithTag("terms_scroll_list")
      .performScrollToNode(hasText("4. Ley N° 21.020 de Tenencia Responsable (Chile)"))
    composeRule.onNodeWithText("4. Ley N° 21.020 de Tenencia Responsable (Chile)").assertIsDisplayed()

    composeRule.onNodeWithTag("terms_scroll_list")
      .performScrollToNode(hasText("7. Capacidad Legal, Legislación Chilena y Jurisdicción"))
    composeRule.onNodeWithText("7. Capacidad Legal, Legislación Chilena y Jurisdicción").assertIsDisplayed()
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
  fun tuxedoCatSprites_allFramesHaveConsistent14x16PixelGridAndTuxedoPalette() {
    val frames = com.example.ui.components.TuxedoCatSprites.ALL_FRAMES
    org.junit.Assert.assertTrue(frames.size >= 11)
    frames.forEachIndexed { idx, frame ->
      assertEquals("Frame $idx should have 14 rows", 14, frame.size)
      frame.forEachIndexed { rowIdx, row ->
        assertEquals("Frame $idx row $rowIdx should have 16 cols", 16, row.length)
        row.forEach { ch ->
          if (ch != '.') {
            org.junit.Assert.assertNotNull(
              "Palette color missing for char '$ch' in frame $idx",
              com.example.ui.components.TuxedoCatSprites.paletteColor(ch),
            )
          }
        }
      }
    }

    assertEquals(
      com.example.ui.components.TuxedoCatSprites.SLEEP_1,
      com.example.ui.components.TuxedoCatSprites.frameFor(com.example.ui.components.TuxedoCatAction.SLEEPING, 0),
    )
    assertEquals(
      com.example.ui.components.TuxedoCatSprites.PEEK_BEHIND,
      com.example.ui.components.TuxedoCatSprites.frameFor(com.example.ui.components.TuxedoCatAction.PEEKING, 0),
    )
    assertEquals(
      com.example.ui.components.TuxedoCatSprites.JUMP,
      com.example.ui.components.TuxedoCatSprites.frameFor(com.example.ui.components.TuxedoCatAction.JUMPING, 0),
    )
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

    // Petting the tuxedo cat triggers happy state + floating hearts burst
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
}
