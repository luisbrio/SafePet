package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.example.R
import com.example.ai.ScannedPostDraft
import com.example.auth.AuthManager
import com.example.data.model.AdoptionPost
import com.example.data.model.PetPost
import com.example.data.model.PostCategory
import com.example.data.repository.AdoptionRepository
import com.example.data.repository.DirectChatRepository
import com.example.data.repository.SafePetRepository
import com.example.ui.components.AnimalTypePill
import com.example.ui.components.BlockUserConfirmDialog
import com.example.ui.components.BlockedUsersManagementDialog
import com.example.ui.components.CategoryPill
import com.example.ui.components.PostMediaThumbnail
import com.example.ui.components.ReportChatUserDialog
import com.example.ui.components.SafePetCommunityMap
import com.example.ui.components.TuxedoCatBehaviorEffect
import com.example.ui.components.TuxedoCatController
import com.example.ui.components.TuxedoCatLayer
import com.example.ui.components.TuxedoCatOverlaySlot
import com.example.ui.components.UserQuickProfileDialog
import com.example.ui.components.categoryStyle
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.rememberTuxedoCatController
import com.example.ui.theme.AuthLogoTerracotta
import com.example.ui.theme.DarkLavenderContainer
import com.example.ui.theme.DarkLavenderInk
import com.example.ui.theme.DarkSelectedChipWarm
import com.example.ui.theme.GpsBlueAccent
import com.example.ui.theme.LavenderDeepInk
import com.example.ui.theme.LavenderPastel
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.PublishOrange
import com.example.ui.theme.SelectedChipDarkBrown
import com.example.ui.viewmodel.AdoptionViewModel
import com.example.ui.viewmodel.DirectChatViewModel
import com.example.ui.viewmodel.SafePetViewModel
import com.example.ui.viewmodel.UiState
import com.example.util.CompanionPet
import com.example.util.CompanionPreferences
import com.example.util.GeoPointData
import com.example.util.LocationHelper
import com.example.util.NearbyNotificationManager
import com.example.util.ThemeMode
import com.example.util.ThemePreferences
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class MainTab {
  MAP,
  ADOPTION,
  MESSAGES,
}

private enum class ActiveOverlaySheet {
  NONE,
  PUBLISH,
  DETAIL,
  VET_DETAIL,
  ALERTS,
  PROFILE,
  ADOPTION_PUBLISH,
  ADOPTION_DETAIL,
  ADOPTION_INBOX,
  ADOPTION_CHAT,
  DIRECT_CHAT,
  LEGAL_TERMS,
  POSTER_SCANNER,
}

private data class ReportTargetState(
  val userId: String,
  val userName: String,
  val chatId: String? = null,
  val messageId: String? = null,
  val messageExcerpt: String? = null,
)

@Composable
fun MainFeatureScreen(
  currentUserId: String,
  initialOpenPostId: String? = null,
  onConsumeInitialPostId: () -> Unit = {},
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val viewModel: SafePetViewModel = viewModel(
    key = currentUserId,
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        val databaseId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        SafePetViewModel(
          repository = SafePetRepository(db, Firebase.auth),
          currentUserId = currentUserId,
          appContext = app,
        )
      }
    },
  )

  val adoptionViewModel: AdoptionViewModel = viewModel(
    key = "adoption_$currentUserId",
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        val databaseId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        AdoptionViewModel(
          repository = AdoptionRepository(db, Firebase.auth),
          currentUserId = currentUserId,
        )
      }
    },
  )

  val directChatViewModel: DirectChatViewModel = viewModel(
    key = "direct_chat_$currentUserId",
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        val databaseId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        DirectChatViewModel(
          repository = DirectChatRepository(db, Firebase.auth),
          currentUserId = currentUserId,
        )
      }
    },
  )

  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val commentsState by viewModel.activePostComments.collectAsStateWithLifecycle()
  val adoptionUiState by adoptionViewModel.uiState.collectAsStateWithLifecycle()
  val adoptionCommentsState by adoptionViewModel.activeComments.collectAsStateWithLifecycle()
  val activeChatMessagesState by adoptionViewModel.activeMessages.collectAsStateWithLifecycle()
  val directUiState by directChatViewModel.uiState.collectAsStateWithLifecycle()
  val directMessagesState by directChatViewModel.activeMessages.collectAsStateWithLifecycle()
  val draftSimilarState by viewModel.draftSimilarState.collectAsStateWithLifecycle()
  val detailSimilarState by viewModel.detailSimilarState.collectAsStateWithLifecycle()

  var currentTab by remember { mutableStateOf(MainTab.MAP) }
  var activeSheet by remember { mutableStateOf(ActiveOverlaySheet.NONE) }
  var chatReturnSheet by remember { mutableStateOf(ActiveOverlaySheet.NONE) }
  var publishInitialGeo by remember { mutableStateOf(GeoPointData(-33.4372, -70.6506, "")) }
  var publishGpsAcquired by remember { mutableStateOf(false) }
  var editingPost by remember { mutableStateOf<PetPost?>(null) }
  var editingAdoption by remember { mutableStateOf<AdoptionPost?>(null) }
  var scannedPostDraft by remember { mutableStateOf<ScannedPostDraft?>(null) }
  var previewMatchedPostId by remember { mutableStateOf<String?>(null) }

  var pendingBlockTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
  var pendingReportTarget by remember { mutableStateOf<ReportTargetState?>(null) }
  var showBlockedUsersDialog by remember { mutableStateOf(false) }

  var cameraTarget by remember { mutableStateOf<GeoPointData?>(null) }
  var cameraMoveNonce by remember { mutableIntStateOf(0) }
  var pendingPublishSheet by remember { mutableStateOf<ActiveOverlaySheet?>(null) }

  val snackbarHostState = remember { SnackbarHostState() }
  val selectedCompanion by CompanionPreferences.companionPetFlow(context)
    .collectAsStateWithLifecycle(initialValue = CompanionPet.CAT)
  val selectedThemeMode by ThemePreferences.themeModeFlow(context)
    .collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
  val tuxedoCatController = rememberTuxedoCatController()
  val isCatCompanionVisible = activeSheet == ActiveOverlaySheet.NONE &&
    currentTab != MainTab.MESSAGES &&
    selectedCompanion != CompanionPet.NONE

  TuxedoCatBehaviorEffect(
    controller = tuxedoCatController,
    enabled = isCatCompanionVisible,
    pet = selectedCompanion,
  )

  var catInitialized by remember { mutableStateOf(false) }
  LaunchedEffect(currentTab, uiState.isListMode) {
    if (!catInitialized) {
      catInitialized = true
    } else {
      tuxedoCatController.nudgeCuriosity()
    }
  }

  var hasPromptedNotificationPermission by remember(currentUserId) { mutableStateOf(false) }

  BackHandler(enabled = currentTab != MainTab.MAP && activeSheet == ActiveOverlaySheet.NONE) {
    currentTab = MainTab.MAP
  }

  val notifPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { _ -> }

  fun requestNotificationPermissionIfNeeded() {
    if (!hasPromptedNotificationPermission &&
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      !NearbyNotificationManager.hasNotificationPermission(context)
    ) {
      hasPromptedNotificationPermission = true
      notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  val locationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) { grants ->
    val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
      grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    val targetPublishSheet = pendingPublishSheet
    val wasPendingPublish = targetPublishSheet != null
    if (granted) {
      viewModel.refreshUserGpsLocation { geo ->
        cameraTarget = geo
        cameraMoveNonce++
        if (pendingPublishSheet != null) {
          val dest = pendingPublishSheet!!
          pendingPublishSheet = null
          publishInitialGeo = geo
          publishGpsAcquired = true
          activeSheet = dest
        }
      }
    } else if (targetPublishSheet != null) {
      pendingPublishSheet = null
      val fallback = uiState.userLocation ?: GeoPointData(-33.4372, -70.6506, "Ubicación manual")
      publishInitialGeo = fallback
      publishGpsAcquired = false
      activeSheet = targetPublishSheet
    }
    if (!wasPendingPublish) {
      requestNotificationPermissionIfNeeded()
    }
  }

  fun hasLocationPermission(): Boolean {
    return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
      PackageManager.PERMISSION_GRANTED ||
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
      PackageManager.PERMISSION_GRANTED
  }

  fun launchPublishFlow(targetSheet: ActiveOverlaySheet) {
    if (targetSheet == ActiveOverlaySheet.PUBLISH) {
      editingPost = null
      scannedPostDraft = null
    } else if (targetSheet == ActiveOverlaySheet.ADOPTION_PUBLISH) {
      editingAdoption = null
    }
    if (hasLocationPermission()) {
      val currentKnown = uiState.userLocation
      if (currentKnown != null) {
        publishInitialGeo = currentKnown
        publishGpsAcquired = true
        activeSheet = targetSheet
      }
      viewModel.refreshUserGpsLocation { freshGeo ->
        publishInitialGeo = freshGeo
        publishGpsAcquired = true
        if (activeSheet != targetSheet) {
          activeSheet = targetSheet
        }
      }
      if (currentKnown == null) {
        publishInitialGeo = GeoPointData(-33.4372, -70.6506, "Obteniendo GPS...")
        publishGpsAcquired = false
        activeSheet = targetSheet
      }
    } else {
      pendingPublishSheet = targetSheet
      locationPermissionLauncher.launch(
        arrayOf(
          Manifest.permission.ACCESS_FINE_LOCATION,
          Manifest.permission.ACCESS_COARSE_LOCATION,
        )
      )
    }
  }

  // Acquire GPS first, then request notification permission sequentially on first entry
  LaunchedEffect(currentUserId) {
    if (hasLocationPermission()) {
      viewModel.refreshUserGpsLocation { geo ->
        if (cameraTarget == null) {
          cameraTarget = geo
          cameraMoveNonce++
        }
      }
      requestNotificationPermissionIfNeeded()
    } else {
      locationPermissionLauncher.launch(
        arrayOf(
          Manifest.permission.ACCESS_FINE_LOCATION,
          Manifest.permission.ACCESS_COARSE_LOCATION,
        )
      )
    }
  }

  LaunchedEffect(uiState.userLocation) {
    adoptionViewModel.updateUserLocation(uiState.userLocation)
  }

  // Deep link from notification tap
  LaunchedEffect(initialOpenPostId, uiState.postsState) {
    if (!initialOpenPostId.isNullOrBlank() && uiState.postsState is UiState.Success) {
      val post = (uiState.postsState as UiState.Success<List<PetPost>>).data
        .firstOrNull { it.id == initialOpenPostId }
      if (post != null) {
        currentTab = MainTab.MAP
        viewModel.selectPost(post.id)
        cameraTarget = GeoPointData(post.latitude, post.longitude, post.locationLabel)
        cameraMoveNonce++
        activeSheet = ActiveOverlaySheet.DETAIL
      }
      onConsumeInitialPostId()
    }
  }

  // Show feedback banners from both view models
  LaunchedEffect(uiState.bannerMessage) {
    val msg = uiState.bannerMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearBanner()
  }

  LaunchedEffect(adoptionUiState.allAdoptions) {
    if (adoptionUiState.allAdoptions.isNotEmpty()) {
      adoptionViewModel.checkAdoptionLifecycle(context, adoptionUiState.allAdoptions)
    }
  }

  LaunchedEffect(adoptionUiState.bannerMessage) {
    val msg = adoptionUiState.bannerMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    adoptionViewModel.clearBanner()
  }

  LaunchedEffect(directUiState.bannerMessage) {
    val msg = directUiState.bannerMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    directChatViewModel.clearBanner()
  }

  val nearbyCount = remember(uiState.visiblePosts, uiState.userLocation, uiState.userProfile) {
    val loc = uiState.userLocation ?: return@remember uiState.visiblePosts.size
    val radius = (uiState.userProfile?.alertRadiusKm ?: 5L).toDouble()
    uiState.visiblePosts.count {
      it.status == "active" &&
        LocationHelper.distanceKm(loc.latitude, loc.longitude, it.latitude, it.longitude) <= radius
    }
  }

  val blockedIds = directUiState.blockedUserIds
  val adoptionChatsCount = (adoptionUiState.chatsState as? UiState.Success)?.data.orEmpty().count { chat ->
    val otherId = if (chat.ownerId == currentUserId) chat.adopterId else chat.ownerId
    otherId !in blockedIds
  }
  val directChatsCount = (directUiState.chatsState as? UiState.Success)?.data.orEmpty().count { chat ->
    chat.otherParticipantId(currentUserId) !in blockedIds
  }
  val chatsCount = adoptionChatsCount + directChatsCount

  Box(modifier = Modifier.fillMaxSize()) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val useNavigationRail = maxWidth >= 600.dp

      Row(modifier = Modifier.fillMaxSize()) {
      if (useNavigationRail) {
        NavigationRail(
          containerColor = MaterialTheme.colorScheme.surface,
        ) {
          Spacer(modifier = Modifier.height(16.dp))
          NavigationRailItem(
            selected = currentTab == MainTab.MAP,
            onClick = { currentTab = MainTab.MAP },
            icon = { Icon(Icons.Rounded.Map, contentDescription = "Mapa") },
            label = { Text("Mapa") },
            modifier = Modifier.testTag("rail_tab_map"),
          )
          NavigationRailItem(
            selected = currentTab == MainTab.ADOPTION,
            onClick = { currentTab = MainTab.ADOPTION },
            icon = { Icon(Icons.Rounded.VolunteerActivism, contentDescription = "Adopción") },
            label = { Text("Adopción") },
            modifier = Modifier.testTag("rail_tab_adoption"),
          )
          NavigationRailItem(
            selected = currentTab == MainTab.MESSAGES,
            onClick = { currentTab = MainTab.MESSAGES },
            icon = {
              BadgedBox(
                badge = {
                  if (chatsCount > 0) {
                    Badge(containerColor = MaterialTheme.colorScheme.secondary) {
                      Text(chatsCount.coerceAtMost(99).toString())
                    }
                  }
                }
              ) {
                Icon(Icons.Rounded.MailOutline, contentDescription = "Mensajes privados")
              }
            },
            label = { Text("Mensajes") },
            modifier = Modifier.testTag("nav_tab_messages"),
          )
        }
      }

      Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
          SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
              .navigationBarsPadding()
              .padding(bottom = if (!useNavigationRail && activeSheet == ActiveOverlaySheet.NONE) 88.dp else 12.dp),
          )
        },
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight(),
      ) { innerPadding ->
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        ) {
          when (currentTab) {
            MainTab.MAP -> {
              // 1. Primary Map or List View (full-bleed beneath floating top bar & bottom bar)
              if (uiState.isListMode) {
                PostsFeedView(
                  postsState = uiState.postsState,
                  posts = uiState.visiblePosts,
                  userLocation = uiState.userLocation,
                  onPostClick = { post ->
                    viewModel.selectPost(post.id)
                    activeSheet = ActiveOverlaySheet.DETAIL
                  },
                  onUserClick = { uid, name ->
                    directChatViewModel.openUserQuickProfile(uid, name)
                  },
                  modifier = Modifier.fillMaxSize(),
                )
              } else {
                SafePetCommunityMap(
                  posts = uiState.visiblePosts,
                  selectedPostId = uiState.selectedPostId,
                  userLocation = uiState.userLocation,
                  cameraTarget = cameraTarget,
                  cameraMoveNonce = cameraMoveNonce,
                  onPostSelected = { post ->
                    viewModel.selectPost(post.id)
                    cameraTarget = GeoPointData(post.latitude, post.longitude, post.locationLabel)
                    cameraMoveNonce++
                  },
                  onMapTapBackground = {
                    if (uiState.selectedPostId != null) {
                      viewModel.selectPost(null)
                    }
                    if (uiState.selectedVetClinicId != null) {
                      viewModel.clearSelectedVetClinic()
                    }
                  },
                  vetClinics = uiState.visibleVetClinics,
                  selectedVetClinicId = uiState.selectedVetClinicId,
                  onVetClinicSelected = { clinic ->
                    cameraTarget = GeoPointData(clinic.latitude, clinic.longitude, clinic.name)
                    cameraMoveNonce++
                    viewModel.selectVetClinic(clinic)
                    activeSheet = ActiveOverlaySheet.VET_DETAIL
                  },
                  onMapViewportChanged = { lat, lng ->
                    viewModel.loadVetClinicsNear(lat, lng)
                  },
                  modifier = Modifier.fillMaxSize(),
                )
              }

              // Floating Bottom Overlays on Map (Active Count Pill, GPS Recenter FAB, Selected Preview Card)
              val bottomOverlayClearance = if (!useNavigationRail && activeSheet == ActiveOverlaySheet.NONE) 98.dp else 20.dp
              val selectedPost = uiState.selectedPost

              if (!uiState.isListMode && selectedPost == null && activeSheet == ActiveOverlaySheet.NONE) {
                MapBottomOverlayControls(
                  activeCount = uiState.visiblePosts.size,
                  onScanPosterClick = {
                    editingPost = null
                    scannedPostDraft = null
                    activeSheet = ActiveOverlaySheet.POSTER_SCANNER
                  },
                  onRecenterGpsClick = {
                    if (hasLocationPermission()) {
                      viewModel.refreshUserGpsLocation { geo ->
                        cameraTarget = geo
                        cameraMoveNonce++
                      }
                    } else {
                      locationPermissionLauncher.launch(
                        arrayOf(
                          Manifest.permission.ACCESS_FINE_LOCATION,
                          Manifest.permission.ACCESS_COARSE_LOCATION,
                        )
                      )
                    }
                  },
                  modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 0.dp)
                    .padding(bottom = bottomOverlayClearance),
                )
              }

              // Selected Pin Preview Card
              androidx.compose.animation.AnimatedVisibility(
                visible = !uiState.isListMode && selectedPost != null && activeSheet == ActiveOverlaySheet.NONE,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                  .align(Alignment.BottomCenter)
                  .navigationBarsPadding()
                  .padding(bottom = bottomOverlayClearance, start = 16.dp, end = 16.dp),
              ) {
                if (selectedPost != null) {
                  SelectedPostPreviewCard(
                    post = selectedPost,
                    userLocation = uiState.userLocation,
                    onOpenDetails = { activeSheet = ActiveOverlaySheet.DETAIL },
                    onClose = { viewModel.selectPost(null) },
                    modifier = Modifier.widthIn(max = 560.dp),
                  )
                }
              }
            } // end MainTab.MAP

            MainTab.ADOPTION -> {
              AdoptionGalleryScreen(
                uiState = adoptionUiState,
                currentUserId = currentUserId,
                onSelectAnimalType = { adoptionViewModel.setAnimalFilter(it) },
                onUpdateFilters = { adoptionViewModel.updateFilters(it) },
                onResetFilters = { adoptionViewModel.resetFilters() },
                onToggleLayout = { adoptionViewModel.toggleGalleryLayout() },
                onOpenAdoptionDetail = { adoption ->
                  adoptionViewModel.selectAdoption(adoption.id)
                  activeSheet = ActiveOverlaySheet.ADOPTION_DETAIL
                },
                onStartPrivateChat = { adoption ->
                  adoptionViewModel.startPrivateChatWithOwner(adoption) {
                    chatReturnSheet = ActiveOverlaySheet.NONE
                    activeSheet = ActiveOverlaySheet.ADOPTION_CHAT
                  }
                },
                onPublishAdoptionClick = {
                  launchPublishFlow(ActiveOverlaySheet.ADOPTION_PUBLISH)
                },
                chatsCount = chatsCount,
                onOpenMessages = { activeSheet = ActiveOverlaySheet.ADOPTION_INBOX },
                onUserClick = { uid, name ->
                  directChatViewModel.openUserQuickProfile(uid, name)
                },
                topHeaderSpacerHeight = 58.dp,
                showPublishFab = useNavigationRail,
              )
            }

            MainTab.MESSAGES -> {
              AdoptionChatsInboxScreen(
                chatsState = adoptionUiState.chatsState,
                allAdoptions = adoptionUiState.allAdoptions,
                currentUserId = currentUserId,
                onOpenChat = { chat ->
                  adoptionViewModel.openChat(chat)
                  chatReturnSheet = ActiveOverlaySheet.NONE
                  activeSheet = ActiveOverlaySheet.ADOPTION_CHAT
                },
                directChatsState = directUiState.chatsState,
                blockedUserIds = directUiState.blockedUserIds,
                blockedCount = directUiState.blockedUsers.size,
                onOpenDirectChat = { chat ->
                  directChatViewModel.openChat(chat)
                  chatReturnSheet = ActiveOverlaySheet.NONE
                  activeSheet = ActiveOverlaySheet.DIRECT_CHAT
                },
                onOpenBlockedUsers = { showBlockedUsersDialog = true },
              )
            }
          }

          // Persistent Floating Top Bar (SafePet Logo top-left, [Mapa | Adopción] tabs center, Avatar top-right) + Map Filters
          if (currentTab != MainTab.MESSAGES) {
            Column(
              modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              SafePetTopModeHeader(
                currentTab = currentTab,
                photoUrl = uiState.userProfile?.photoUrl,
                onSelectMapTab = { currentTab = MainTab.MAP },
                onSelectAdoptionTab = { currentTab = MainTab.ADOPTION },
                onOpenProfile = { activeSheet = ActiveOverlaySheet.PROFILE },
              )

              if (currentTab == MainTab.MAP) {
                MapCategoryFilterChipsRow(
                  selectedCategoryFilter = uiState.selectedCategoryFilter,
                  showResolvedPosts = uiState.showResolvedPosts,
                  onSelectCategory = { viewModel.setCategoryFilter(it) },
                  onToggleResolved = { viewModel.toggleShowResolved() },
                )

                if (!uiState.isListMode) {
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 14.dp),
                  ) {
                    VetClinicsFloatingTogglePill(
                      showVetClinics = uiState.showVetClinics,
                      onToggleVetClinics = { viewModel.toggleShowVetClinics() },
                      modifier = Modifier.align(Alignment.CenterEnd),
                    )
                  }
                }
              }
            }
          }

          // Floating Bottom Navigation Bar with Large Centered Round "Publicar" Button
          if (!useNavigationRail && activeSheet == ActiveOverlaySheet.NONE) {
            SafePetBottomNavBar(
              currentTab = currentTab,
              isListMode = uiState.isListMode,
              nearbyCount = nearbyCount,
              onSelectMap = {
                currentTab = MainTab.MAP
                if (uiState.isListMode) viewModel.toggleListMode()
              },
              onSelectList = {
                currentTab = MainTab.MAP
                if (!uiState.isListMode) viewModel.toggleListMode()
              },
              onPublishClick = {
                val target = if (currentTab == MainTab.ADOPTION) {
                  ActiveOverlaySheet.ADOPTION_PUBLISH
                } else {
                  ActiveOverlaySheet.PUBLISH
                }
                launchPublishFlow(target)
              },
              onOpenAlerts = { activeSheet = ActiveOverlaySheet.ALERTS },
              onOpenProfile = { activeSheet = ActiveOverlaySheet.PROFILE },
              catController = if (isCatCompanionVisible) tuxedoCatController else null,
              companionPet = selectedCompanion,
              modifier = Modifier.align(Alignment.BottomCenter),
            )
          } else if (useNavigationRail && isCatCompanionVisible) {
            Box(
              modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 16.dp, bottom = 12.dp)
                .width(240.dp),
            ) {
              TuxedoCatOverlaySlot(
                controller = tuxedoCatController,
                layer = TuxedoCatLayer.BEHIND_UX,
                pet = selectedCompanion,
              )
              TuxedoCatOverlaySlot(
                controller = tuxedoCatController,
                layer = TuxedoCatLayer.ON_TOP_UX,
                pet = selectedCompanion,
              )
            }
          }
        }
      }
      }
    }

    // 4. Full-screen Overlay Flows
    when (activeSheet) {
      ActiveOverlaySheet.PUBLISH -> {
        val currentEdit = editingPost
        val allPosts = (uiState.postsState as? UiState.Success)?.data.orEmpty()
        val previewMatchedPost = previewMatchedPostId?.let { targetId ->
          allPosts.firstOrNull { it.id == targetId }
        }

        LaunchedEffect(previewMatchedPost?.id) {
          val matchTarget = previewMatchedPost
          if (matchTarget != null) {
            viewModel.selectPost(matchTarget.id)
            viewModel.loadSimilarPostsForDetail(matchTarget)
          }
        }

        Box(modifier = Modifier.fillMaxSize()) {
          PublishPostSheet(
            initialLocation = currentEdit?.let {
              GeoPointData(it.latitude, it.longitude, it.locationLabel)
            } ?: scannedPostDraft?.locationGeo ?: publishInitialGeo,
            isGpsAcquired = if (currentEdit != null) {
              !currentEdit.manualLocation
            } else if (scannedPostDraft != null) {
              !scannedPostDraft!!.isManualLocation
            } else {
              publishGpsAcquired
            },
            isPublishing = uiState.isPublishing,
            editingPost = currentEdit,
            initialDraft = if (currentEdit == null) scannedPostDraft else null,
            onRequestRefreshGps = { onResult ->
              if (hasLocationPermission()) {
                viewModel.refreshUserGpsLocation { geo -> onResult(geo) }
              } else {
                locationPermissionLauncher.launch(
                  arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                  )
                )
              }
            },
            onPublish = { category, animalType, title, desc, lat, lng, label, isManual, media ->
              viewModel.publishPost(
                category = category,
                animalType = animalType,
                title = title,
                description = desc,
                latitude = lat,
                longitude = lng,
                locationLabel = label,
                isManualLocation = isManual,
                media = media,
                onSuccess = {
                  viewModel.clearDraftSimilarity()
                  previewMatchedPostId = null
                  scannedPostDraft = null
                  cameraTarget = GeoPointData(lat, lng, label)
                  cameraMoveNonce++
                  activeSheet = ActiveOverlaySheet.NONE
                  tuxedoCatController.nudgeCuriosity()
                },
              )
            },
            onSaveEdit = { postId, category, animalType, title, desc, status, lat, lng, label, isManual, mediaType, mediaBase64, thumbBase64 ->
              viewModel.updatePost(
                postId = postId,
                category = category,
                animalType = animalType,
                title = title,
                description = desc,
                status = status,
                latitude = lat,
                longitude = lng,
                locationLabel = label,
                isManualLocation = isManual,
                mediaType = mediaType,
                mediaBase64 = mediaBase64,
                thumbnailBase64 = thumbBase64,
                onSuccess = {
                  viewModel.clearDraftSimilarity()
                  previewMatchedPostId = null
                  scannedPostDraft = null
                  cameraTarget = GeoPointData(lat, lng, label)
                  cameraMoveNonce++
                  editingPost = null
                  activeSheet = ActiveOverlaySheet.DETAIL
                },
              )
            },
            similarState = draftSimilarState,
            onSearchSimilar = { bmp, cat, animal, lat, lng, titleHint, descHint, excludeId ->
              viewModel.searchSimilarForDraft(
                bitmap = bmp,
                category = cat,
                animalType = animal,
                latitude = lat,
                longitude = lng,
                titleHint = titleHint,
                descriptionHint = descHint,
                excludePostId = excludeId,
              )
            },
            onOpenSimilarPost = { matchedPost ->
              previewMatchedPostId = matchedPost.id
            },
            onDismiss = {
              val wasEditing = editingPost != null
              editingPost = null
              scannedPostDraft = null
              previewMatchedPostId = null
              viewModel.clearDraftSimilarity()
              activeSheet = if (wasEditing) ActiveOverlaySheet.DETAIL else ActiveOverlaySheet.NONE
            },
          )

          if (previewMatchedPost != null) {
            PostDetailSheet(
              post = previewMatchedPost,
              currentUserId = currentUserId,
              userLocation = uiState.userLocation,
              commentsState = commentsState,
              isSubmittingComment = uiState.isSubmittingComment,
              alreadyReported = previewMatchedPost.id in uiState.reportedPostIds,
              onSendComment = { text, onSent ->
                viewModel.submitComment(previewMatchedPost, text, onSent)
              },
              onMarkResolved = { postId -> viewModel.markPostResolved(postId) },
              onExtendExpiry = { targetPost -> viewModel.extendPostExpiry(targetPost) },
              onEditPost = { targetPost ->
                previewMatchedPostId = null
                editingPost = targetPost
                activeSheet = ActiveOverlaySheet.PUBLISH
              },
              onDeletePost = { postId ->
                viewModel.deletePost(postId) { previewMatchedPostId = null }
              },
              onReportPost = { reason, details ->
                viewModel.reportPost(previewMatchedPost.id, reason, details) {
                  previewMatchedPostId = null
                }
              },
              onCenterOnMap = { targetPost ->
                previewMatchedPostId = null
                editingPost = null
                viewModel.clearDraftSimilarity()
                if (uiState.isListMode) viewModel.toggleListMode()
                cameraTarget = GeoPointData(targetPost.latitude, targetPost.longitude, targetPost.locationLabel)
                cameraMoveNonce++
                activeSheet = ActiveOverlaySheet.NONE
              },
              onUserClick = { uid, name ->
                chatReturnSheet = ActiveOverlaySheet.PUBLISH
                directChatViewModel.openUserQuickProfile(uid, name)
              },
              similarState = detailSimilarState,
              onRefreshSimilar = { target ->
                viewModel.loadSimilarPostsForDetail(target, forceRefresh = true)
              },
              onOpenSimilarPost = { nextMatch ->
                previewMatchedPostId = nextMatch.id
              },
              onDismiss = {
                previewMatchedPostId = null
                viewModel.selectPost(null)
              },
            )
          }
        }
      }

      ActiveOverlaySheet.POSTER_SCANNER -> {
        PosterScannerSheet(
          initialLocation = uiState.userLocation ?: GeoPointData(-33.4372, -70.6506, "Ubicación manual"),
          onUseDraft = { draft ->
            editingPost = null
            scannedPostDraft = draft
            if (draft.locationGeo != null) {
              publishInitialGeo = draft.locationGeo
              publishGpsAcquired = !draft.isManualLocation
            }
            activeSheet = ActiveOverlaySheet.PUBLISH
          },
          onDismiss = {
            activeSheet = ActiveOverlaySheet.NONE
          },
        )
      }

      ActiveOverlaySheet.DETAIL -> {
        val post = uiState.selectedPost
        if (post == null) {
          activeSheet = ActiveOverlaySheet.NONE
        } else {
          LaunchedEffect(post.id) {
            viewModel.loadSimilarPostsForDetail(post)
          }
          PostDetailSheet(
            post = post,
            currentUserId = currentUserId,
            userLocation = uiState.userLocation,
            commentsState = commentsState,
            isSubmittingComment = uiState.isSubmittingComment,
            alreadyReported = post.id in uiState.reportedPostIds,
            onSendComment = { text, onSent ->
              viewModel.submitComment(post, text, onSent)
            },
            onMarkResolved = { postId -> viewModel.markPostResolved(postId) },
            onExtendExpiry = { targetPost -> viewModel.extendPostExpiry(targetPost) },
            onEditPost = { targetPost ->
              editingPost = targetPost
              activeSheet = ActiveOverlaySheet.PUBLISH
            },
            onDeletePost = { postId ->
              viewModel.deletePost(postId) { activeSheet = ActiveOverlaySheet.NONE }
            },
            onReportPost = { reason, details ->
              viewModel.reportPost(post.id, reason, details) {
                activeSheet = ActiveOverlaySheet.NONE
              }
            },
            onCenterOnMap = { targetPost ->
              if (uiState.isListMode) viewModel.toggleListMode()
              cameraTarget = GeoPointData(targetPost.latitude, targetPost.longitude, targetPost.locationLabel)
              cameraMoveNonce++
              activeSheet = ActiveOverlaySheet.NONE
            },
            onUserClick = { uid, name ->
              directChatViewModel.openUserQuickProfile(uid, name)
            },
            similarState = detailSimilarState,
            onRefreshSimilar = { target ->
              viewModel.loadSimilarPostsForDetail(target, forceRefresh = true)
            },
            onOpenSimilarPost = { matchedPost ->
              viewModel.selectPost(matchedPost.id)
            },
            onDismiss = { activeSheet = ActiveOverlaySheet.NONE },
          )
        }
      }

      ActiveOverlaySheet.VET_DETAIL -> {
        val clinic = uiState.selectedVetClinic
        val detailState = uiState.vetClinicDetailState
        if (clinic == null || detailState == null) {
          activeSheet = ActiveOverlaySheet.NONE
        } else {
          VetClinicDetailSheet(
            clinic = clinic,
            detailState = detailState,
            userLocation = uiState.userLocation,
            onRetry = { viewModel.retrySelectedVetClinicDetails() },
            onDismiss = {
              viewModel.clearSelectedVetClinic()
              activeSheet = ActiveOverlaySheet.NONE
            },
          )
        }
      }

      ActiveOverlaySheet.ALERTS -> {
        NearbyAlertsSheet(
          posts = uiState.visiblePosts,
          userLocation = uiState.userLocation,
          notificationsEnabled = uiState.userProfile?.notificationsEnabled ?: true,
          radiusKm = (uiState.userProfile?.alertRadiusKm ?: 5L).toInt(),
          onToggleNotifications = { enabled, radius ->
            viewModel.updateNotificationSettings(enabled, radius)
          },
          onRequestNotificationPermission = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
          },
          onSelectPost = { post ->
            viewModel.selectPost(post.id)
            cameraTarget = GeoPointData(post.latitude, post.longitude, post.locationLabel)
            cameraMoveNonce++
            activeSheet = ActiveOverlaySheet.DETAIL
          },
          onDismiss = { activeSheet = ActiveOverlaySheet.NONE },
        )
      }

      ActiveOverlaySheet.PROFILE -> {
        val allPosts = (uiState.postsState as? UiState.Success)?.data.orEmpty()
        ProfileSheet(
          currentUserId = currentUserId,
          userEmail = Firebase.auth.currentUser?.email,
          userProfile = uiState.userProfile,
          allPosts = allPosts,
          onSaveProfile = { name, barrio ->
            viewModel.updateProfileInfo(name, barrio)
          },
          onSelectPost = { post ->
            viewModel.selectPost(post.id)
            cameraTarget = GeoPointData(post.latitude, post.longitude, post.locationLabel)
            cameraMoveNonce++
            activeSheet = ActiveOverlaySheet.DETAIL
          },
          onSignOut = {
            AuthManager.signOut(credentialManager, scope)
          },
          onDismiss = { activeSheet = ActiveOverlaySheet.NONE },
          chatsCount = chatsCount,
          onOpenMessages = { activeSheet = ActiveOverlaySheet.ADOPTION_INBOX },
          blockedCount = directUiState.blockedUsers.size,
          onOpenBlockedUsers = { showBlockedUsersDialog = true },
          onOpenTerms = { activeSheet = ActiveOverlaySheet.LEGAL_TERMS },
          selectedCompanion = selectedCompanion,
          onSelectCompanion = { chosenPet ->
            scope.launch {
              CompanionPreferences.setCompanionPet(context, chosenPet)
            }
          },
          selectedThemeMode = selectedThemeMode,
          onSelectThemeMode = { chosenMode ->
            scope.launch {
              ThemePreferences.setThemeMode(context, chosenMode)
            }
          },
        )
      }

      ActiveOverlaySheet.ADOPTION_PUBLISH -> {
        val currentEditAdoption = editingAdoption
        PublishAdoptionSheet(
          initialLocation = currentEditAdoption?.let {
            GeoPointData(it.latitude, it.longitude, it.locationLabel)
          } ?: publishInitialGeo,
          isGpsAcquired = if (currentEditAdoption != null) !currentEditAdoption.manualLocation else publishGpsAcquired,
          isPublishing = adoptionUiState.isPublishing,
          editingAdoption = currentEditAdoption,
          onRequestRefreshGps = { onResult ->
            if (hasLocationPermission()) {
              viewModel.refreshUserGpsLocation { geo -> onResult(geo) }
            } else {
              locationPermissionLauncher.launch(
                arrayOf(
                  Manifest.permission.ACCESS_FINE_LOCATION,
                  Manifest.permission.ACCESS_COARSE_LOCATION,
                )
              )
            }
          },
          onPublish = { petName, animalType, sex, ageGroup, size, breed, desc, vaccinated, sterilized, lat, lng, label, isManual, photoBase64 ->
            adoptionViewModel.publishAdoption(
              petName = petName,
              animalType = animalType,
              sex = sex,
              ageGroup = ageGroup,
              size = size,
              breed = breed,
              description = desc,
              vaccinated = vaccinated,
              sterilized = sterilized,
              latitude = lat,
              longitude = lng,
              locationLabel = label,
              isManualLocation = isManual,
              photoBase64 = photoBase64,
              onSuccess = {
                currentTab = MainTab.ADOPTION
                activeSheet = ActiveOverlaySheet.NONE
              },
            )
          },
          onSaveEdit = { adoptionId, petName, animalType, sex, ageGroup, size, breed, desc, vaccinated, sterilized, status, lat, lng, label, isManual, photoBase64 ->
            adoptionViewModel.updateAdoption(
              adoptionId = adoptionId,
              petName = petName,
              animalType = animalType,
              sex = sex,
              ageGroup = ageGroup,
              size = size,
              breed = breed,
              description = desc,
              vaccinated = vaccinated,
              sterilized = sterilized,
              status = status,
              latitude = lat,
              longitude = lng,
              locationLabel = label,
              isManualLocation = isManual,
              photoBase64 = photoBase64,
              onSuccess = {
                editingAdoption = null
                activeSheet = ActiveOverlaySheet.ADOPTION_DETAIL
              },
            )
          },
          onDismiss = {
            val wasEditing = editingAdoption != null
            editingAdoption = null
            activeSheet = if (wasEditing) ActiveOverlaySheet.ADOPTION_DETAIL else ActiveOverlaySheet.NONE
          },
        )
      }

      ActiveOverlaySheet.ADOPTION_DETAIL -> {
        val adoption = adoptionUiState.selectedAdoption
        if (adoption == null) {
          activeSheet = ActiveOverlaySheet.NONE
        } else {
          AdoptionDetailSheet(
            adoption = adoption,
            currentUserId = currentUserId,
            userLocation = uiState.userLocation,
            commentsState = adoptionCommentsState,
            isSubmittingComment = adoptionUiState.isSubmittingComment,
            isOpeningChat = adoptionUiState.isOpeningChat,
            alreadyReported = adoption.id in adoptionUiState.reportedAdoptionIds,
            onSendComment = { text, onSent ->
              adoptionViewModel.submitComment(adoption, text, onSent)
            },
            onStartPrivateChat = { target ->
              adoptionViewModel.startPrivateChatWithOwner(target) {
                chatReturnSheet = ActiveOverlaySheet.ADOPTION_DETAIL
                activeSheet = ActiveOverlaySheet.ADOPTION_CHAT
              }
            },
            onMarkAsAdopted = { adoptionId ->
              adoptionViewModel.markAsAdopted(adoptionId)
            },
            onExtendExpiry = { targetAdoption ->
              adoptionViewModel.extendAdoptionExpiry(targetAdoption)
            },
            onEditAdoption = { targetAdoption ->
              editingAdoption = targetAdoption
              activeSheet = ActiveOverlaySheet.ADOPTION_PUBLISH
            },
            onDeleteAdoption = { adoptionId ->
              adoptionViewModel.deleteAdoption(adoptionId) {
                activeSheet = ActiveOverlaySheet.NONE
              }
            },
            onReportAdoption = { reason, details ->
              adoptionViewModel.reportAdoption(adoption.id, reason, details) {
                activeSheet = ActiveOverlaySheet.NONE
              }
            },
            onUserClick = { uid, name ->
              directChatViewModel.openUserQuickProfile(uid, name)
            },
            onDismiss = { activeSheet = ActiveOverlaySheet.NONE },
          )
        }
      }

      ActiveOverlaySheet.ADOPTION_INBOX -> {
        AdoptionChatsInboxScreen(
          chatsState = adoptionUiState.chatsState,
          allAdoptions = adoptionUiState.allAdoptions,
          currentUserId = currentUserId,
          onOpenChat = { chat ->
            adoptionViewModel.openChat(chat)
            chatReturnSheet = ActiveOverlaySheet.ADOPTION_INBOX
            activeSheet = ActiveOverlaySheet.ADOPTION_CHAT
          },
          directChatsState = directUiState.chatsState,
          blockedUserIds = directUiState.blockedUserIds,
          blockedCount = directUiState.blockedUsers.size,
          onOpenDirectChat = { chat ->
            directChatViewModel.openChat(chat)
            chatReturnSheet = ActiveOverlaySheet.ADOPTION_INBOX
            activeSheet = ActiveOverlaySheet.DIRECT_CHAT
          },
          onOpenBlockedUsers = { showBlockedUsersDialog = true },
          onBack = { activeSheet = ActiveOverlaySheet.NONE },
        )
      }

      ActiveOverlaySheet.ADOPTION_CHAT -> {
        val activeChat = adoptionUiState.activeChat
        if (activeChat == null) {
          activeSheet = ActiveOverlaySheet.NONE
        } else {
          val linked = adoptionUiState.allAdoptions.firstOrNull { it.id == activeChat.adoptionId }
          val otherId = if (activeChat.ownerId == currentUserId) activeChat.adopterId else activeChat.ownerId
          val otherName = (if (activeChat.ownerId == currentUserId) activeChat.adopterName else activeChat.ownerName).ifBlank { "Usuario" }
          val isBlocked = otherId in directUiState.blockedUserIds
          AdoptionChatThreadScreen(
            chat = activeChat,
            linkedAdoption = linked,
            currentUserId = currentUserId,
            messagesState = activeChatMessagesState,
            isSending = adoptionUiState.isSendingMessage,
            isBlockedByMe = isBlocked,
            isUpdatingSafety = directUiState.isUpdatingSafety,
            onSendMessage = { text, onSent ->
              adoptionViewModel.sendMessage(text, onSent)
            },
            onOpenPetDetail = if (linked != null) {
              {
                adoptionViewModel.selectAdoption(linked.id)
                activeSheet = ActiveOverlaySheet.ADOPTION_DETAIL
              }
            } else {
              null
            },
            onOpenOtherProfile = {
              directChatViewModel.openUserQuickProfile(otherId, otherName)
            },
            onRequestBlockUser = { pendingBlockTarget = otherId to otherName },
            onUnblockUser = { directChatViewModel.unblockUser(otherId, otherName) },
            onRequestReportUser = {
              pendingReportTarget = ReportTargetState(
                userId = otherId,
                userName = otherName,
                chatId = activeChat.id,
              )
            },
            onRequestReportMessage = { msg ->
              pendingReportTarget = ReportTargetState(
                userId = msg.senderId.ifBlank { otherId },
                userName = msg.senderName.ifBlank { otherName },
                chatId = activeChat.id,
                messageId = msg.id,
                messageExcerpt = msg.text,
              )
            },
            onBack = {
              adoptionViewModel.closeChat()
              activeSheet = chatReturnSheet
            },
          )
        }
      }

      ActiveOverlaySheet.DIRECT_CHAT -> {
        val activeDirectChat = directUiState.activeChat
        if (activeDirectChat == null) {
          activeSheet = ActiveOverlaySheet.NONE
        } else {
          val otherId = activeDirectChat.otherParticipantId(currentUserId)
          val otherName = activeDirectChat.otherParticipantName(currentUserId).ifBlank { "Usuario" }
          val otherPhoto = activeDirectChat.otherParticipantPhotoUrl(currentUserId)
          val isBlocked = otherId in directUiState.blockedUserIds
          DirectChatThreadScreen(
            chat = activeDirectChat,
            currentUserId = currentUserId,
            messagesState = directMessagesState,
            isSending = directUiState.isSendingMessage,
            isBlockedByMe = isBlocked,
            isUpdatingSafety = directUiState.isUpdatingSafety,
            onSendMessage = { text, onSent ->
              directChatViewModel.sendMessage(text, onSent)
            },
            onOpenOtherProfile = {
              directChatViewModel.openUserQuickProfile(otherId, otherName, otherPhoto)
            },
            onRequestBlockUser = { pendingBlockTarget = otherId to otherName },
            onUnblockUser = { directChatViewModel.unblockUser(otherId, otherName) },
            onRequestReportUser = {
              pendingReportTarget = ReportTargetState(
                userId = otherId,
                userName = otherName,
                chatId = activeDirectChat.id,
              )
            },
            onRequestReportMessage = { msg ->
              pendingReportTarget = ReportTargetState(
                userId = msg.senderId.ifBlank { otherId },
                userName = msg.senderName.ifBlank { otherName },
                chatId = activeDirectChat.id,
                messageId = msg.id,
                messageExcerpt = msg.text,
              )
            },
            onBack = {
              directChatViewModel.closeChat()
              activeSheet = chatReturnSheet
            },
          )
        }
      }

      ActiveOverlaySheet.LEGAL_TERMS -> {
        TermsAcceptanceScreen(
          isReadOnly = true,
          onBack = { activeSheet = ActiveOverlaySheet.PROFILE },
        )
      }

      ActiveOverlaySheet.NONE -> Unit
    }

    // 5. Floating User Quick Profile Popup + Block / Report Safety Dialogs
    directUiState.quickProfileTarget?.let { target ->
      UserQuickProfileDialog(
        target = target,
        isSelf = target.userId == currentUserId,
        isBlocked = target.userId in directUiState.blockedUserIds,
        isOpeningChat = directUiState.isOpeningChat,
        isUpdatingSafety = directUiState.isUpdatingSafety,
        onDismiss = { directChatViewModel.dismissQuickProfile() },
        onSendPrivateMessage = {
          directChatViewModel.startPrivateChatWithUser(
            targetUserId = target.userId,
            targetUserName = target.displayName,
            targetPhotoUrl = target.photoUrl,
          ) {
            if (activeSheet != ActiveOverlaySheet.DIRECT_CHAT) {
              chatReturnSheet = activeSheet
            }
            activeSheet = ActiveOverlaySheet.DIRECT_CHAT
          }
        },
        onBlockUser = {
          directChatViewModel.dismissQuickProfile()
          pendingBlockTarget = target.userId to target.displayName
        },
        onUnblockUser = {
          directChatViewModel.unblockUser(target.userId, target.displayName)
        },
        onReportUser = {
          directChatViewModel.dismissQuickProfile()
          pendingReportTarget = ReportTargetState(
            userId = target.userId,
            userName = target.displayName,
          )
        },
      )
    }

    pendingBlockTarget?.let { (targetId, targetName) ->
      BlockUserConfirmDialog(
        targetName = targetName,
        isBusy = directUiState.isUpdatingSafety,
        onConfirm = {
          directChatViewModel.blockUser(targetId, targetName) {
            pendingBlockTarget = null
          }
        },
        onDismiss = { pendingBlockTarget = null },
      )
    }

    pendingReportTarget?.let { reportTarget ->
      ReportChatUserDialog(
        targetUserName = reportTarget.userName,
        messageExcerpt = reportTarget.messageExcerpt,
        alreadyBlocked = reportTarget.userId in directUiState.blockedUserIds,
        isBusy = directUiState.isUpdatingSafety,
        onDismiss = { pendingReportTarget = null },
        onSubmit = { reason, details, alsoBlock ->
          directChatViewModel.reportUserOrMessage(
            reportedUserId = reportTarget.userId,
            reportedUserName = reportTarget.userName,
            reason = reason,
            details = details,
            alsoBlock = alsoBlock,
            chatId = reportTarget.chatId,
            messageId = reportTarget.messageId,
            messageExcerpt = reportTarget.messageExcerpt,
          ) {
            pendingReportTarget = null
          }
        },
      )
    }

    if (showBlockedUsersDialog) {
      BlockedUsersManagementDialog(
        blockedUsers = directUiState.blockedUsers,
        isBusy = directUiState.isUpdatingSafety,
        onUnblock = { blocked ->
          directChatViewModel.unblockUser(blocked.blockedUserId, blocked.blockedUserName)
        },
        onDismiss = { showBlockedUsersDialog = false },
      )
    }
  }
}

@Composable
private fun SafePetTopModeHeader(
  currentTab: MainTab,
  photoUrl: String?,
  onSelectMapTab: () -> Unit,
  onSelectAdoptionTab: () -> Unit,
  onOpenProfile: () -> Unit,
) {
  BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
    val isCompactHeader = maxWidth < 390.dp
    val logoWidth = (maxWidth * 0.25f).coerceIn(82.dp, 114.dp)

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(if (isCompactHeader) 4.dp else 6.dp),
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 10.dp, end = 4.dp),
    ) {
      // Top-left SafePet logo wordmark floating directly without a white card
      Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
          .width(logoWidth)
          .testTag("main_top_wordmark"),
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_safepet_wordmark_sticker),
          contentDescription = stringResource(R.string.app_name),
          contentScale = ContentScale.Fit,
          modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(776f / 224f)
            .testTag("main_top_wordmark_sticker"),
        )
      }

      // Center [Mapa | Adopción] pill switcher with animated sliding terracotta indicator
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.weight(1f),
      ) {
        TopModeSegmentedSwitcher(
          currentTab = currentTab,
          compact = isCompactHeader,
          onSelectMapTab = onSelectMapTab,
          onSelectAdoptionTab = onSelectAdoptionTab,
        )
      }

      // Top-right circular profile avatar (48dp touch target)
      IconButton(
        onClick = onOpenProfile,
        modifier = Modifier.testTag("profile_button"),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = CircleShape,
          shadowElevation = 4.dp,
          border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface),
          modifier = Modifier.size(38.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            if (!photoUrl.isNullOrBlank()) {
              AsyncImage(
                model = photoUrl,
                contentDescription = "Mi perfil",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .fillMaxSize()
                  .clip(CircleShape),
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = "Mi perfil",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }
  }
}

private data class TopModeSegmentBounds(
  val leftPx: Int,
  val size: IntSize,
)

@Composable
private fun TopModeSegmentedSwitcher(
  currentTab: MainTab,
  compact: Boolean,
  onSelectMapTab: () -> Unit,
  onSelectAdoptionTab: () -> Unit,
) {
  val density = LocalDensity.current
  val activeTab = if (currentTab == MainTab.ADOPTION) MainTab.ADOPTION else MainTab.MAP
  var tabBounds by remember { mutableStateOf<Map<MainTab, TopModeSegmentBounds>>(emptyMap()) }
  val targetBounds = tabBounds[activeTab]

  val pillOffsetX = remember { Animatable(0f) }
  val pillWidth = remember { Animatable(0f) }
  val pillHeight = remember { Animatable(0f) }
  var hasSnappedInitial by remember { mutableStateOf(false) }

  LaunchedEffect(activeTab, targetBounds) {
    val bounds = targetBounds ?: return@LaunchedEffect
    if (bounds.size.width <= 0 || bounds.size.height <= 0) return@LaunchedEffect
    if (!hasSnappedInitial) {
      pillOffsetX.snapTo(bounds.leftPx.toFloat())
      pillWidth.snapTo(bounds.size.width.toFloat())
      pillHeight.snapTo(bounds.size.height.toFloat())
      hasSnappedInitial = true
    } else {
      val animSpec = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 520f,
      )
      launch { pillOffsetX.animateTo(bounds.leftPx.toFloat(), animSpec) }
      launch { pillWidth.animateTo(bounds.size.width.toFloat(), animSpec) }
      launch { pillHeight.animateTo(bounds.size.height.toFloat(), animSpec) }
    }
  }

  val pillBrush = remember {
    Brush.verticalGradient(
      colors = listOf(
        Color(0xFFD57254),
        AuthLogoTerracotta,
      ),
    )
  }

  Surface(
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
    shape = RoundedCornerShape(50),
    shadowElevation = 6.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)),
  ) {
    Box(modifier = Modifier.padding(3.dp)) {
      if (hasSnappedInitial && pillWidth.value > 0f && pillHeight.value > 0f) {
        Box(
          modifier = Modifier
            .offset { IntOffset(pillOffsetX.value.toInt(), 0) }
            .width(with(density) { pillWidth.value.toDp() })
            .height(with(density) { pillHeight.value.toDp() })
            .shadow(elevation = 2.dp, shape = RoundedCornerShape(50), clip = false)
            .clip(RoundedCornerShape(50))
            .background(brush = pillBrush),
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.selectableGroup(),
      ) {
        TopModeTabSegment(
          selected = activeTab == MainTab.MAP,
          selectedIcon = Icons.Rounded.Map,
          unselectedIcon = Icons.Outlined.Map,
          label = "Mapa",
          compact = compact,
          showStaticFallbackFill = !hasSnappedInitial,
          onClick = onSelectMapTab,
          modifier = Modifier
            .onGloballyPositioned { coords ->
              val updated = TopModeSegmentBounds(
                leftPx = coords.positionInParent().x.toInt(),
                size = coords.size,
              )
              if (tabBounds[MainTab.MAP] != updated) {
                tabBounds = tabBounds + (MainTab.MAP to updated)
              }
            }
            .testTag("nav_tab_map"),
        )
        TopModeTabSegment(
          selected = activeTab == MainTab.ADOPTION,
          selectedIcon = Icons.Rounded.Home,
          unselectedIcon = Icons.Outlined.Home,
          label = "Adopción",
          compact = compact,
          showStaticFallbackFill = !hasSnappedInitial,
          onClick = onSelectAdoptionTab,
          modifier = Modifier
            .onGloballyPositioned { coords ->
              val updated = TopModeSegmentBounds(
                leftPx = coords.positionInParent().x.toInt(),
                size = coords.size,
              )
              if (tabBounds[MainTab.ADOPTION] != updated) {
                tabBounds = tabBounds + (MainTab.ADOPTION to updated)
              }
            }
            .testTag("nav_tab_adoption"),
        )
      }
    }
  }
}

@Composable
private fun TopModeTabSegment(
  selected: Boolean,
  selectedIcon: ImageVector,
  unselectedIcon: ImageVector,
  label: String,
  compact: Boolean,
  showStaticFallbackFill: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val contentColor by animateColorAsState(
    targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
    animationSpec = tween(durationMillis = 180),
    label = "topModeTabColor",
  )

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp),
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(50))
      .then(
        if (selected && showStaticFallbackFill) {
          Modifier.background(AuthLogoTerracotta)
        } else {
          Modifier
        },
      )
      .selectable(
        selected = selected,
        role = Role.Tab,
        onClick = onClick,
      )
      .padding(horizontal = if (compact) 9.dp else 11.dp, vertical = 7.dp),
  ) {
    Icon(
      imageVector = if (selected) selectedIcon else unselectedIcon,
      contentDescription = null,
      tint = contentColor,
      modifier = Modifier.size(if (compact) 15.dp else 16.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge.copy(
        fontSize = if (compact) 12.sp else 13.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      ),
      color = contentColor,
      maxLines = 1,
      softWrap = false,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun MapCategoryFilterChipsRow(
  selectedCategoryFilter: PostCategory?,
  showResolvedPosts: Boolean,
  onSelectCategory: (PostCategory?) -> Unit,
  onToggleResolved: () -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  val allSelectedContainer = if (isDark) DarkSelectedChipWarm else SelectedChipDarkBrown
  val allSelectedContent = if (isDark) SelectedChipDarkBrown else Color.White
  val resolvedSelectedContainer = if (isDark) DarkLavenderContainer else LavenderPastel
  val resolvedSelectedContent = if (isDark) DarkLavenderInk else LavenderDeepInk

  Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState())
      .padding(horizontal = 14.dp),
  ) {
    val allSelected = selectedCategoryFilter == null
    FilterChip(
      selected = allSelected,
      onClick = { onSelectCategory(null) },
      shape = RoundedCornerShape(50),
      label = {
        Text(
          text = "Todas",
          fontWeight = if (allSelected) FontWeight.Bold else FontWeight.Medium,
        )
      },
      leadingIcon = {
        Icon(
          imageVector = Icons.Rounded.Pets,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
      },
      colors = FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        labelColor = MaterialTheme.colorScheme.onSurface,
        iconColor = MaterialTheme.colorScheme.onSurface,
        selectedContainerColor = allSelectedContainer,
        selectedLabelColor = allSelectedContent,
        selectedLeadingIconColor = allSelectedContent,
      ),
      border = FilterChipDefaults.filterChipBorder(
        enabled = true,
        selected = allSelected,
        borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
        selectedBorderColor = allSelectedContainer,
      ),
      elevation = FilterChipDefaults.filterChipElevation(elevation = 3.dp),
      modifier = Modifier.testTag("filter_chip_all"),
    )

    PostCategory.entries.forEach { cat ->
      val style = categoryStyle(cat, darkTheme = isDark)
      val selected = selectedCategoryFilter == cat
      val chipLabel = when (cat) {
        PostCategory.LOST -> "Perdido"
        PostCategory.FOUND -> "Encontrado"
        PostCategory.ABUSE -> "Maltrato"
      }
      val chipIcon = when (cat) {
        PostCategory.LOST -> Icons.Rounded.Search
        PostCategory.FOUND -> Icons.Rounded.FavoriteBorder
        PostCategory.ABUSE -> Icons.Outlined.Shield
      }
      FilterChip(
        selected = selected,
        onClick = { onSelectCategory(if (selected) null else cat) },
        shape = RoundedCornerShape(50),
        label = {
          Text(
            text = chipLabel,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
          )
        },
        leadingIcon = {
          Icon(
            imageVector = chipIcon,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        },
        colors = FilterChipDefaults.filterChipColors(
          containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
          labelColor = MaterialTheme.colorScheme.onSurface,
          iconColor = MaterialTheme.colorScheme.onSurface,
          selectedContainerColor = style.containerColor,
          selectedLabelColor = style.contentColor,
          selectedLeadingIconColor = style.contentColor,
        ),
        border = FilterChipDefaults.filterChipBorder(
          enabled = true,
          selected = selected,
          borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
        ),
        elevation = FilterChipDefaults.filterChipElevation(elevation = 3.dp),
        modifier = Modifier.testTag("filter_chip_${cat.key}"),
      )
    }

    FilterChip(
      selected = showResolvedPosts,
      onClick = onToggleResolved,
      shape = RoundedCornerShape(50),
      label = { Text("Resueltos") },
      leadingIcon = {
        Icon(
          imageVector = Icons.Rounded.CheckCircle,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
      },
      colors = FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        labelColor = MaterialTheme.colorScheme.onSurface,
        iconColor = MaterialTheme.colorScheme.onSurface,
        selectedContainerColor = resolvedSelectedContainer,
        selectedLabelColor = resolvedSelectedContent,
        selectedLeadingIconColor = resolvedSelectedContent,
      ),
      border = FilterChipDefaults.filterChipBorder(
        enabled = true,
        selected = showResolvedPosts,
        borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
      ),
      elevation = FilterChipDefaults.filterChipElevation(elevation = 3.dp),
    )
  }
}

@Composable
private fun VetClinicsFloatingTogglePill(
  showVetClinics: Boolean,
  onToggleVetClinics: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isDark = LocalIsDarkTheme.current
  val trackColor by animateColorAsState(
    targetValue = if (showVetClinics) Color(0xFFD93025) else if (isDark) Color(0xFF5D504B) else Color(0xFFCFC6BE),
    label = "vet_toggle_track_color",
  )
  val thumbOffset by animateDpAsState(
    targetValue = if (showVetClinics) 14.dp else 0.dp,
    animationSpec = spring(),
    label = "vet_toggle_thumb_offset",
  )

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(50))
      .toggleable(
        value = showVetClinics,
        role = Role.Switch,
        onValueChange = { onToggleVetClinics() },
      )
      .semantics {
        contentDescription = "Mostrar u ocultar clínicas veterinarias"
      }
      .testTag("vet_clinics_toggle"),
  ) {
    Surface(
      color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
      shape = RoundedCornerShape(50),
      shadowElevation = 4.dp,
      border = BorderStroke(
        width = 1.dp,
        color = if (showVetClinics) {
          Color(0xFFD93025).copy(alpha = 0.42f)
        } else {
          MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
        },
      ),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(start = 8.dp, end = 7.dp, top = 5.dp, bottom = 5.dp),
      ) {
        Surface(
          color = Color.White,
          shape = CircleShape,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.size(18.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = null,
              tint = Color(0xFFD93025),
              modifier = Modifier.size(13.dp),
            )
          }
        }
        Text(
          text = "VETS",
          style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.ExtraBold,
            fontSize = 11.5.sp,
            letterSpacing = 0.5.sp,
          ),
          color = if (showVetClinics) {
            if (isDark) Color(0xFFFF8A80) else Color(0xFFB3261E)
          } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
          },
        )
        Box(
          contentAlignment = Alignment.CenterStart,
          modifier = Modifier
            .size(width = 32.dp, height = 18.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .padding(2.dp),
        ) {
          Surface(
            color = Color.White,
            shape = CircleShape,
            shadowElevation = 1.5.dp,
            modifier = Modifier
              .offset(x = thumbOffset)
              .size(14.dp),
          ) {}
        }
      }
    }
  }
}

@Composable
internal fun MapBottomOverlayControls(
  activeCount: Int,
  onScanPosterClick: () -> Unit,
  onRecenterGpsClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(
    modifier = modifier.fillMaxWidth(),
  ) {
    val useCompactCount = maxWidth < 430.dp
    val countText = when {
      useCompactCount && activeCount == 1 -> "1 activa"
      useCompactCount -> "$activeCount activas"
      activeCount == 1 -> "1 publicación activa"
      else -> "$activeCount publicaciones activas"
    }

    Column(
      horizontalAlignment = Alignment.End,
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      FloatingActionButton(
        onClick = onRecenterGpsClick,
        shape = CircleShape,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = GpsBlueAccent,
        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
        modifier = Modifier
          .size(48.dp)
          .testTag("recenter_gps_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.MyLocation,
          contentDescription = "Centrar en mi ubicación GPS",
          modifier = Modifier.size(22.dp),
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
          shape = RoundedCornerShape(50),
          shadowElevation = 4.dp,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
          modifier = Modifier
            .weight(1f, fill = false)
            .testTag("active_posts_count_pill"),
        ) {
          Text(
            text = countText,
            style = MaterialTheme.typography.labelLarge.copy(
              fontWeight = FontWeight.SemiBold,
              fontSize = 13.sp,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
          )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Surface(
          color = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          shape = RoundedCornerShape(50),
          shadowElevation = 6.dp,
          modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onScanPosterClick)
            .testTag("scan_poster_map_button"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.DocumentScanner,
              contentDescription = "Escanear cartel de mascota",
              modifier = Modifier.size(19.dp),
            )
            Text(
              text = "Escanear cartel",
              style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SafePetBottomNavBar(
  currentTab: MainTab,
  isListMode: Boolean,
  nearbyCount: Int,
  onSelectMap: () -> Unit,
  onSelectList: () -> Unit,
  onPublishClick: () -> Unit,
  onOpenAlerts: () -> Unit,
  onOpenProfile: () -> Unit,
  catController: TuxedoCatController? = null,
  companionPet: CompanionPet = CompanionPet.CAT,
  modifier: Modifier = Modifier,
) {
  Box(
    contentAlignment = Alignment.BottomCenter,
    modifier = modifier
      .fillMaxWidth()
      .navigationBarsPadding()
      .padding(start = 10.dp, end = 10.dp, bottom = 8.dp),
  ) {
    Box(
      contentAlignment = Alignment.TopCenter,
      modifier = Modifier.widthIn(max = 580.dp),
    ) {
      // Behind-UX pass: tucked behind the top rim of the white nav bar and behind the Publish circle
      if (catController != null) {
        TuxedoCatOverlaySlot(
          controller = catController,
          layer = TuxedoCatLayer.BEHIND_UX,
          pet = companionPet,
          modifier = Modifier
            .align(Alignment.TopCenter)
            .offset(y = (-62).dp),
        )
      }

      Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        shape = RoundedCornerShape(30.dp),
        shadowElevation = 12.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 18.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 6.dp),
        ) {
          BottomBarNavItem(
            selected = currentTab == MainTab.MAP && !isListMode,
            icon = Icons.Outlined.Map,
            label = "Mapa",
            onClick = onSelectMap,
            modifier = Modifier
              .weight(1f)
              .testTag("bottom_nav_map"),
          )

          BottomBarNavItem(
            selected = currentTab == MainTab.MAP && isListMode,
            icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
            label = "Lista",
            onClick = onSelectList,
            modifier = Modifier
              .weight(1f)
              .testTag("toggle_list_map_button"),
          )

          // Center slot aligned under the raised circular Publish button
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom,
            modifier = Modifier
              .weight(1.05f)
              .defaultMinSize(minHeight = 52.dp)
              .clip(RoundedCornerShape(18.dp))
              .clickable(onClick = onPublishClick)
              .padding(top = 26.dp, bottom = 2.dp),
          ) {
            Text(
              text = "Publicar",
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
              ),
              color = PublishOrange,
              maxLines = 1,
            )
          }

          BottomBarNavItem(
            selected = false,
            icon = Icons.Outlined.Notifications,
            label = "Avisos",
            badgeCount = nearbyCount,
            onClick = onOpenAlerts,
            modifier = Modifier
              .weight(1f)
              .testTag("alerts_button"),
          )

          BottomBarNavItem(
            selected = false,
            icon = Icons.Outlined.Person,
            label = "Perfil",
            onClick = onOpenProfile,
            modifier = Modifier
              .weight(1f)
              .testTag("bottom_nav_profile"),
          )
        }
      }

      // Large, centered, elevated circular "Publicar" button matching mockup
      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = CircleShape,
        shadowElevation = 10.dp,
        modifier = Modifier
          .align(Alignment.TopCenter)
          .size(62.dp)
          .clip(CircleShape)
          .clickable(onClick = onPublishClick)
          .testTag("publish_fab"),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .fillMaxSize()
            .padding(4.dp)
            .background(PublishOrange, CircleShape),
        ) {
          Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = "Publicar",
            tint = Color.White,
            modifier = Modifier.size(30.dp),
          )
        }
      }

      // On-top-UX pass: walks/naps along the top ledge of the bar and arcs gracefully over center
      if (catController != null) {
        TuxedoCatOverlaySlot(
          controller = catController,
          layer = TuxedoCatLayer.ON_TOP_UX,
          pet = companionPet,
          modifier = Modifier
            .align(Alignment.TopCenter)
            .offset(y = (-62).dp),
        )
      }
    }
  }
}

@Composable
private fun BottomBarNavItem(
  selected: Boolean,
  icon: ImageVector,
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  badgeCount: Int = 0,
) {
  val contentColor = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier = modifier
      .defaultMinSize(minHeight = 52.dp)
      .clip(RoundedCornerShape(18.dp))
      .clickable(onClick = onClick)
      .padding(vertical = 4.dp),
  ) {
    BadgedBox(
      badge = {
        if (badgeCount > 0) {
          Badge(containerColor = PublishOrange, contentColor = Color.White) {
            Text(badgeCount.coerceAtMost(99).toString())
          }
        }
      }
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = contentColor,
        modifier = Modifier.size(22.dp),
      )
    }
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        fontSize = 11.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      ),
      color = contentColor,
      maxLines = 1,
    )
  }
}

@Composable
private fun SelectedPostPreviewCard(
  post: PetPost,
  userLocation: GeoPointData?,
  onOpenDetails: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val dist = remember(userLocation, post.latitude, post.longitude) {
    userLocation?.let {
      LocationHelper.formatDistance(
        LocationHelper.distanceKm(it.latitude, it.longitude, post.latitude, post.longitude)
      )
    }
  }

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(24.dp),
    shadowElevation = 10.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier
      .fillMaxWidth()
      .clickable { onOpenDetails() }
      .testTag("selected_post_preview_card"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(12.dp),
    ) {
      PostMediaThumbnail(
        post = post,
        modifier = Modifier.size(78.dp),
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          CategoryPill(category = post.postCategory, isResolved = post.isResolved)
          if (dist != null) {
            Text(
              text = dist,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
        Text(
          text = post.title,
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
              imageVector = Icons.Rounded.LocationOn,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
              text = post.locationLabel.ifBlank { "En el mapa" },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.ChatBubbleOutline,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
              text = post.commentCount.toString(),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
      IconButton(onClick = onClose) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = "Cerrar vista previa",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun PostsFeedView(
  postsState: UiState<List<PetPost>>,
  posts: List<PetPost>,
  userLocation: GeoPointData?,
  onPostClick: (PetPost) -> Unit,
  onUserClick: (userId: String, userName: String) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier = modifier,
  ) {
    when (postsState) {
      is UiState.Loading -> {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          CircularProgressIndicator()
        }
      }
      is UiState.Error -> {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        ) {
          Text(
            text = postsState.message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
      is UiState.Success -> {
        if (posts.isEmpty()) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
              .fillMaxSize()
              .padding(32.dp),
          ) {
            Image(
              painter = painterResource(id = R.drawable.img_empty_pets),
              contentDescription = "Sin publicaciones todavía",
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .size(220.dp)
                .clip(RoundedCornerShape(28.dp)),
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
              text = "No hay reportes en esta categoría",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "Usa el botón Publicar para reportar una mascota perdida, encontrada o denunciar maltrato.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        } else {
          LazyColumn(
            contentPadding = PaddingValues(
              top = 122.dp,
              bottom = 116.dp,
              start = 16.dp,
              end = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
              .fillMaxSize()
              .statusBarsPadding(),
          ) {
            items(posts, key = { it.id }) { post ->
              val dist = userLocation?.let {
                LocationHelper.formatDistance(
                  LocationHelper.distanceKm(it.latitude, it.longitude, post.latitude, post.longitude)
                )
              }
              Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { onPostClick(post) },
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(14.dp),
                ) {
                  PostMediaThumbnail(
                    post = post,
                    modifier = Modifier.size(82.dp),
                  )
                  Spacer(modifier = Modifier.width(12.dp))
                  Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                  ) {
                    Row(
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      CategoryPill(category = post.postCategory, isResolved = post.isResolved)
                      AnimalTypePill(animalType = post.animalKind)
                    }
                    Text(
                      text = post.title,
                      style = MaterialTheme.typography.titleMedium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "Por ${post.authorName}",
                      style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        textDecoration = TextDecoration.Underline,
                      ),
                      color = MaterialTheme.colorScheme.primary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onUserClick(post.authorId, post.authorName) }
                        .padding(vertical = 2.dp)
                        .testTag("feed_post_author_${post.id}"),
                    )
                    Text(
                      text = buildString {
                        if (dist != null) append("$dist • ")
                        append(post.locationLabel.ifBlank { "En el mapa" })
                        append(" • ${formatRelativeTime(post.createdAt)}")
                      },
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
