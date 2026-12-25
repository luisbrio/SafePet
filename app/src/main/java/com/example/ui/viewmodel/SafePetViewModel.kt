package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.PetSimilarityService
import com.example.ai.SimilarPetMatch
import com.example.data.model.AnimalType
import com.example.data.model.PetPost
import com.example.data.model.PostCategory
import com.example.data.model.PostComment
import com.example.data.model.ReportReason
import com.example.data.model.UserProfile
import com.example.data.model.VetClinic
import com.example.data.model.VetClinicDetails
import com.example.data.repository.SafePetRepository
import com.example.data.repository.VetClinicRepository
import com.example.util.GeoPointData
import com.example.util.LocationHelper
import com.example.util.NearbyNotificationManager
import com.example.util.PreparedMedia
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

sealed interface SimilarityUiState {
  data object Idle : SimilarityUiState
  data object Loading : SimilarityUiState
  data class Success(
    val matches: List<SimilarPetMatch>,
    val evaluatedCandidateCount: Int,
  ) : SimilarityUiState
  data class Error(val message: String) : SimilarityUiState
}

data class MapScreenUiState(
  val postsState: UiState<List<PetPost>> = UiState.Loading,
  val selectedCategoryFilter: PostCategory? = null,
  val showResolvedPosts: Boolean = false,
  val isListMode: Boolean = false,
  val selectedPostId: String? = null,
  val userLocation: GeoPointData? = null,
  val userProfile: UserProfile? = null,
  val reportedPostIds: Set<String> = emptySet(),
  val bannerMessage: String? = null,
  val isPublishing: Boolean = false,
  val isSubmittingComment: Boolean = false,
  val vetClinics: List<VetClinic> = emptyList(),
  val showVetClinics: Boolean = true,
  val isLoadingVetClinics: Boolean = false,
  val selectedVetClinicId: String? = null,
  val vetClinicDetailState: UiState<VetClinicDetails>? = null,
) {
  val visibleVetClinics: List<VetClinic>
    get() = if (showVetClinics) vetClinics else emptyList()

  val selectedVetClinic: VetClinic?
    get() = vetClinics.firstOrNull { it.id == selectedVetClinicId }

  val visiblePosts: List<PetPost>
    get() = when (postsState) {
      is UiState.Success -> {
        postsState.data.filter { post ->
          (showResolvedPosts || post.status == "active") &&
            (selectedCategoryFilter == null || post.postCategory == selectedCategoryFilter)
        }
      }
      else -> emptyList()
    }

  val selectedPost: PetPost?
    get() = when (postsState) {
      is UiState.Success -> postsState.data.firstOrNull { it.id == selectedPostId }
      else -> null
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class SafePetViewModel(
  private val repository: SafePetRepository,
  private val currentUserId: String,
  private val appContext: Context,
  private val vetClinicRepository: VetClinicRepository = VetClinicRepository(),
) : ViewModel() {

  private val _selectedCategoryFilter = MutableStateFlow<PostCategory?>(null)
  private val _showResolvedPosts = MutableStateFlow(false)
  private val _isListMode = MutableStateFlow(false)
  private val _selectedPostId = MutableStateFlow<String?>(null)
  private val _userLocation = MutableStateFlow<GeoPointData?>(null)
  private val _bannerMessage = MutableStateFlow<String?>(null)
  private val _isPublishing = MutableStateFlow(false)
  private val _isSubmittingComment = MutableStateFlow(false)

  private val _vetClinics = MutableStateFlow<List<VetClinic>>(emptyList())
  private val _showVetClinics = MutableStateFlow(true)
  private val _isLoadingVetClinics = MutableStateFlow(false)
  private val _selectedVetClinicId = MutableStateFlow<String?>(null)
  private val _vetClinicDetailState = MutableStateFlow<UiState<VetClinicDetails>?>(null)

  private val _draftSimilarState = MutableStateFlow<SimilarityUiState>(SimilarityUiState.Idle)
  val draftSimilarState: StateFlow<SimilarityUiState> = _draftSimilarState.asStateFlow()

  private val _detailSimilarState = MutableStateFlow<SimilarityUiState>(SimilarityUiState.Idle)
  val detailSimilarState: StateFlow<SimilarityUiState> = _detailSimilarState.asStateFlow()

  private val detailSimilarityCache = LinkedHashMap<String, SimilarityUiState.Success>(24, 0.75f, true)
  private var draftSimilarityJob: Job? = null
  private var detailSimilarityJob: Job? = null

  private var initialSeedCompleted = false
  private var lastVetFetchCenter: Pair<Double, Double>? = null
  private var vetSearchJob: Job? = null
  private var vetDetailJob: Job? = null

  private val postsStateFlow: StateFlow<UiState<List<PetPost>>> =
    repository
      .observeCommunityPosts()
      .map<List<PetPost>, UiState<List<PetPost>>> { posts ->
        handleIncomingPostsForNearbyAlerts(posts)
        UiState.Success(posts)
      }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        emit(UiState.Error(rootError.localizedMessage ?: "No se pudieron cargar las publicaciones."))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  private val userProfileFlow: StateFlow<UserProfile?> =
    repository
      .observeUserProfile(currentUserId)
      .catch { emit(null) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = null,
      )

  private val reportedIdsFlow: StateFlow<Set<String>> =
    repository
      .observeMyReportedPostIds(currentUserId)
      .catch { emit(emptySet()) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptySet(),
      )

  private val vetUiFlow = combine(
    _vetClinics,
    _showVetClinics,
    _isLoadingVetClinics,
    _selectedVetClinicId,
    _vetClinicDetailState,
  ) { clinics, showVets, isLoadingVets, selectedVetId, vetDetailState ->
    VetUiBundle(clinics, showVets, isLoadingVets, selectedVetId, vetDetailState)
  }

  private val baseUiFlow = combine(
    postsStateFlow,
    _selectedCategoryFilter,
    _showResolvedPosts,
    _isListMode,
    _selectedPostId,
    _userLocation,
    userProfileFlow,
    reportedIdsFlow,
    _bannerMessage,
    _isPublishing,
    _isSubmittingComment,
  ) { values ->
    @Suppress("UNCHECKED_CAST")
    MapScreenUiState(
      postsState = values[0] as UiState<List<PetPost>>,
      selectedCategoryFilter = values[1] as PostCategory?,
      showResolvedPosts = values[2] as Boolean,
      isListMode = values[3] as Boolean,
      selectedPostId = values[4] as String?,
      userLocation = values[5] as GeoPointData?,
      userProfile = values[6] as UserProfile?,
      reportedPostIds = values[7] as Set<String>,
      bannerMessage = values[8] as String?,
      isPublishing = values[9] as Boolean,
      isSubmittingComment = values[10] as Boolean,
    )
  }

  val uiState: StateFlow<MapScreenUiState> =
    combine(baseUiFlow, vetUiFlow) { base, vet ->
      base.copy(
        vetClinics = vet.clinics,
        showVetClinics = vet.showVets,
        isLoadingVetClinics = vet.isLoadingVets,
        selectedVetClinicId = vet.selectedVetId,
        vetClinicDetailState = vet.detailState,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = MapScreenUiState(),
    )

  private data class VetUiBundle(
    val clinics: List<VetClinic>,
    val showVets: Boolean,
    val isLoadingVets: Boolean,
    val selectedVetId: String?,
    val detailState: UiState<VetClinicDetails>?,
  )

  val activePostComments: StateFlow<UiState<List<PostComment>>> =
    _selectedPostId
      .flatMapLatest { postId ->
        if (postId.isNullOrBlank()) {
          flowOf(UiState.Success(emptyList()))
        } else {
          repository
            .observeComments(postId)
            .map<List<PostComment>, UiState<List<PostComment>>> { UiState.Success(it) }
            .catch { error ->
              val firestoreError =
                generateSequence(error) { it.cause }
                  .filterIsInstance<FirebaseFirestoreException>()
                  .firstOrNull()
              if (firestoreError == null && error is CancellationException) throw error
              emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Error cargando comentarios"))
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  init {
    viewModelScope.launch {
      val user = Firebase.auth.currentUser
      repository.ensureUserProfile(
        displayName = user?.displayName,
        photoUrl = user?.photoUrl?.toString(),
      )
      val savedLoc = NearbyNotificationManager.getSavedLocation(appContext)
      if (savedLoc != null && _userLocation.value == null) {
        _userLocation.value = GeoPointData(savedLoc.first, savedLoc.second)
        loadVetClinicsNear(savedLoc.first, savedLoc.second)
      } else {
        loadVetClinicsNear(-33.4372, -70.6506)
      }
    }
  }

  fun refreshUserGpsLocation(onLocated: ((GeoPointData) -> Unit)? = null) {
    viewModelScope.launch {
      val loc = LocationHelper.getCurrentLocation(appContext)
      if (loc != null) {
        val label = LocationHelper.reverseGeocodeLabel(appContext, loc.latitude, loc.longitude)
        val geo = GeoPointData(loc.latitude, loc.longitude, label)
        _userLocation.value = geo
        loadVetClinicsNear(loc.latitude, loc.longitude, forceRefresh = true)
        val profile = userProfileFlow.value
        val enabled = profile?.notificationsEnabled ?: true
        val radius = (profile?.alertRadiusKm ?: 5L).toInt()
        NearbyNotificationManager.saveAlertPreferences(
          context = appContext,
          enabled = enabled,
          radiusKm = radius,
          lat = loc.latitude,
          lng = loc.longitude,
        )
        repository.updateProfilePreferences(
          lastKnownLat = loc.latitude,
          lastKnownLng = loc.longitude,
        )
        onLocated?.invoke(geo)
      }
    }
  }

  private fun handleIncomingPostsForNearbyAlerts(posts: List<PetPost>) {
    viewModelScope.launch {
      // Auto-resolve and purge expired posts belonging to the signed-in author
      repository.resolveAndPurgeExpiredPosts(currentUserId, posts)
      NearbyNotificationManager.notifyIfExpiringPosts(
        context = appContext,
        currentUserId = currentUserId,
        posts = posts,
      )
      if (!initialSeedCompleted) {
        NearbyNotificationManager.seedInitialSeenPosts(appContext, posts)
        initialSeedCompleted = true
        return@launch
      }
      val loc = _userLocation.value ?: return@launch
      val profile = userProfileFlow.value
      val enabled = profile?.notificationsEnabled ?: true
      val radius = (profile?.alertRadiusKm ?: 5L).toInt()
      val triggered =
        NearbyNotificationManager.notifyIfNewNearbyPosts(
          context = appContext,
          posts = posts,
          currentUserId = currentUserId,
          userLat = loc.latitude,
          userLng = loc.longitude,
          radiusKm = radius,
          notificationsEnabled = enabled,
        )
      if (triggered.isNotEmpty()) {
        val first = triggered.first()
        _bannerMessage.value = "Nueva alerta cercana: ${first.title}"
      }
    }
  }

  fun setCategoryFilter(category: PostCategory?) {
    _selectedCategoryFilter.value = category
  }

  fun toggleShowResolved() {
    _showResolvedPosts.value = !_showResolvedPosts.value
  }

  fun toggleListMode() {
    _isListMode.value = !_isListMode.value
  }

  fun selectPost(postId: String?) {
    if (postId != null) {
      _selectedVetClinicId.value = null
      _vetClinicDetailState.value = null
    }
    _selectedPostId.value = postId
  }

  fun toggleShowVetClinics() {
    val next = !_showVetClinics.value
    _showVetClinics.value = next
    if (!next) {
      clearSelectedVetClinic()
    } else if (_vetClinics.value.isEmpty()) {
      val loc = _userLocation.value
      loadVetClinicsNear(loc?.latitude ?: -33.4372, loc?.longitude ?: -70.6506, forceRefresh = true)
    }
  }

  fun loadVetClinicsNear(latitude: Double, longitude: Double, forceRefresh: Boolean = false) {
    val prev = lastVetFetchCenter
    if (!forceRefresh &&
      prev != null &&
      _vetClinics.value.isNotEmpty() &&
      LocationHelper.distanceKm(prev.first, prev.second, latitude, longitude) < 1.2
    ) {
      return
    }
    vetSearchJob?.cancel()
    vetSearchJob = viewModelScope.launch {
      if (!forceRefresh) delay(550L)
      _isLoadingVetClinics.value = true
      val result = vetClinicRepository.fetchNearbyVetClinics(latitude, longitude)
      _isLoadingVetClinics.value = false
      result.onSuccess { clinics ->
        lastVetFetchCenter = latitude to longitude
        if (clinics.isNotEmpty()) {
          val merged = (_vetClinics.value + clinics)
            .distinctBy { it.id }
            .sortedBy {
              LocationHelper.distanceKm(latitude, longitude, it.latitude, it.longitude)
            }
            .take(40)
          _vetClinics.value = merged
        }
      }
    }
  }

  fun selectVetClinic(clinic: VetClinic) {
    _selectedPostId.value = null
    _selectedVetClinicId.value = clinic.id
    _vetClinicDetailState.value = UiState.Loading
    vetDetailJob?.cancel()
    vetDetailJob = viewModelScope.launch {
      val result = vetClinicRepository.getVetClinicDetails(clinic)
      result.fold(
        onSuccess = { details ->
          _vetClinicDetailState.value = UiState.Success(details)
        },
        onFailure = { err ->
          _vetClinicDetailState.value = UiState.Error(
            err.localizedMessage ?: "No se pudieron cargar los detalles de la clínica veterinaria."
          )
        },
      )
    }
  }

  fun retrySelectedVetClinicDetails() {
    val clinic = uiState.value.selectedVetClinic ?: return
    selectVetClinic(clinic)
  }

  fun clearSelectedVetClinic() {
    vetDetailJob?.cancel()
    _selectedVetClinicId.value = null
    _vetClinicDetailState.value = null
  }

  fun clearBanner() {
    _bannerMessage.value = null
  }

  fun publishPost(
    category: PostCategory,
    animalType: AnimalType,
    title: String,
    description: String,
    latitude: Double,
    longitude: Double,
    locationLabel: String,
    isManualLocation: Boolean,
    media: PreparedMedia?,
    onSuccess: (String) -> Unit,
  ) {
    viewModelScope.launch {
      _isPublishing.value = true
      val (mediaType, mediaBase64, thumbBase64) = when (media) {
        is PreparedMedia.Image -> Triple("image", media.base64, null)
        is PreparedMedia.Video -> Triple("video", media.videoBase64, media.thumbnailBase64)
        null -> Triple("none", null, null)
      }
      val result =
        repository.createPost(
          category = category,
          animalType = animalType,
          title = title,
          description = description,
          latitude = latitude,
          longitude = longitude,
          locationLabel = locationLabel,
          isManualLocation = isManualLocation,
          mediaType = mediaType,
          mediaBase64 = mediaBase64,
          thumbnailBase64 = thumbBase64,
        )
      _isPublishing.value = false
      result.fold(
        onSuccess = { postId ->
          _selectedPostId.value = postId
          _bannerMessage.value = "¡Publicación compartida en el mapa!"
          onSuccess(postId)
        },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudo publicar el reporte."
        },
      )
    }
  }

  fun updatePost(
    postId: String,
    category: PostCategory,
    animalType: AnimalType,
    title: String,
    description: String,
    status: String,
    latitude: Double,
    longitude: Double,
    locationLabel: String,
    isManualLocation: Boolean,
    mediaType: String,
    mediaBase64: String?,
    thumbnailBase64: String?,
    onSuccess: () -> Unit,
  ) {
    viewModelScope.launch {
      _isPublishing.value = true
      val result =
        repository.updatePost(
          postId = postId,
          category = category,
          animalType = animalType,
          title = title,
          description = description,
          status = status,
          latitude = latitude,
          longitude = longitude,
          locationLabel = locationLabel,
          isManualLocation = isManualLocation,
          mediaType = mediaType,
          mediaBase64 = mediaBase64,
          thumbnailBase64 = thumbnailBase64,
        )
      _isPublishing.value = false
      result.fold(
        onSuccess = {
          _selectedPostId.value = postId
          _bannerMessage.value = "Publicación actualizada."
          onSuccess()
        },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudieron guardar los cambios."
        },
      )
    }
  }

  fun submitComment(post: PetPost, text: String, onSuccess: () -> Unit) {
    val clean = text.trim()
    if (clean.isEmpty()) return
    viewModelScope.launch {
      _isSubmittingComment.value = true
      val result = repository.addComment(post.id, post.status, clean)
      _isSubmittingComment.value = false
      result.fold(
        onSuccess = { onSuccess() },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudo enviar el comentario."
        },
      )
    }
  }

  fun markPostResolved(postId: String) {
    viewModelScope.launch {
      repository.markPostResolved(postId).fold(
        onSuccess = {
          _bannerMessage.value = "¡Qué alegría! Marcado como resuelto."
        },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudo actualizar el estado."
        },
      )
    }
  }

  fun extendPostExpiry(post: PetPost) {
    viewModelScope.launch {
      repository.extendPostExpiry(post).fold(
        onSuccess = {
          _bannerMessage.value = "Plazo extendido +7 días correctamente."
        },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudo extender la publicación."
        },
      )
    }
  }

  fun deletePost(postId: String, onDeleted: () -> Unit) {
    viewModelScope.launch {
      repository.deletePost(postId).fold(
        onSuccess = {
          if (_selectedPostId.value == postId) _selectedPostId.value = null
          _bannerMessage.value = "Publicación eliminada."
          onDeleted()
        },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudo eliminar."
        },
      )
    }
  }

  fun reportPost(postId: String, reason: ReportReason, details: String?, onReported: () -> Unit) {
    viewModelScope.launch {
      repository.reportPost(postId, reason, details).fold(
        onSuccess = { outcome ->
          if (outcome.movedToManualReview) {
            if (_selectedPostId.value == postId) _selectedPostId.value = null
            _bannerMessage.value =
              "La publicación superó las 5 denuncias, se ocultó de la app y quedó en revisión manual."
          } else {
            _bannerMessage.value =
              "Denuncia registrada. La imagen permanecerá difuminada para la comunidad."
          }
          onReported()
        },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudo enviar la denuncia."
        },
      )
    }
  }

  fun updateNotificationSettings(enabled: Boolean, radiusKm: Int) {
    viewModelScope.launch {
      val loc = _userLocation.value
      NearbyNotificationManager.saveAlertPreferences(
        context = appContext,
        enabled = enabled,
        radiusKm = radiusKm,
        lat = loc?.latitude,
        lng = loc?.longitude,
      )
      repository.updateProfilePreferences(
        notificationsEnabled = enabled,
        alertRadiusKm = radiusKm,
      )
    }
  }

  fun updateProfileInfo(displayName: String, neighborhood: String) {
    viewModelScope.launch {
      repository.updateProfilePreferences(
        displayName = displayName,
        neighborhood = neighborhood,
      ).fold(
        onSuccess = { _bannerMessage.value = "Perfil actualizado." },
        onFailure = { err -> _bannerMessage.value = err.localizedMessage ?: "Error al guardar." },
      )
    }
  }

  fun searchSimilarForDraft(
    bitmap: Bitmap?,
    category: PostCategory,
    animalType: AnimalType,
    latitude: Double,
    longitude: Double,
    titleHint: String = "",
    descriptionHint: String = "",
    excludePostId: String? = null,
  ) {
    draftSimilarityJob?.cancel()
    if (bitmap == null || PetSimilarityService.oppositeSearchCategory(category) == null) {
      _draftSimilarState.value = SimilarityUiState.Idle
      return
    }

    val currentPosts = (postsStateFlow.value as? UiState.Success)?.data.orEmpty()
    val candidates = PetSimilarityService.selectCandidatePosts(
      sourceCategory = category,
      sourceAnimalType = animalType,
      sourceLat = latitude,
      sourceLng = longitude,
      allPosts = currentPosts,
      excludePostId = excludePostId,
    )

    if (candidates.isEmpty()) {
      _draftSimilarState.value = SimilarityUiState.Success(
        matches = emptyList(),
        evaluatedCandidateCount = 0,
      )
      return
    }

    draftSimilarityJob = viewModelScope.launch {
      _draftSimilarState.value = SimilarityUiState.Loading
      val result = PetSimilarityService.findSimilarPosts(
        queryBitmap = bitmap,
        queryCategory = category,
        queryAnimalType = animalType,
        queryTitle = titleHint,
        queryDescription = descriptionHint,
        candidates = candidates,
      )
      result.fold(
        onSuccess = { outcome ->
          _draftSimilarState.value = SimilarityUiState.Success(
            matches = outcome.matches,
            evaluatedCandidateCount = outcome.evaluatedCandidateCount,
          )
        },
        onFailure = { err ->
          _draftSimilarState.value = SimilarityUiState.Error(
            err.localizedMessage ?: "No se pudieron buscar coincidencias con IA."
          )
        },
      )
    }
  }

  fun clearDraftSimilarity() {
    draftSimilarityJob?.cancel()
    _draftSimilarState.value = SimilarityUiState.Idle
  }

  fun loadSimilarPostsForDetail(post: PetPost, forceRefresh: Boolean = false) {
    detailSimilarityJob?.cancel()
    val opposite = PetSimilarityService.oppositeSearchCategory(post.postCategory)
    if (opposite == null ||
      post.status != "active" ||
      post.isUnderReview ||
      post.isMediaPurged ||
      post.mediaType == "none"
    ) {
      _detailSimilarState.value = SimilarityUiState.Idle
      return
    }

    val currentPosts = (postsStateFlow.value as? UiState.Success)?.data.orEmpty()
    val candidates = PetSimilarityService.selectCandidatePosts(
      sourceCategory = post.postCategory,
      sourceAnimalType = post.animalKind,
      sourceLat = post.latitude,
      sourceLng = post.longitude,
      allPosts = currentPosts,
      excludePostId = post.id,
    )

    if (candidates.isEmpty()) {
      _detailSimilarState.value = SimilarityUiState.Success(
        matches = emptyList(),
        evaluatedCandidateCount = 0,
      )
      return
    }

    val cacheKey = buildString {
      append(post.id)
      append('|')
      append(post.postCategory.key)
      append('|')
      append(post.animalKind.key)
      append('|')
      append(candidates.joinToString(",") { it.post.id })
    }

    if (!forceRefresh) {
      detailSimilarityCache[cacheKey]?.let { cached ->
        _detailSimilarState.value = cached
        return
      }
    }

    detailSimilarityJob = viewModelScope.launch {
      _detailSimilarState.value = SimilarityUiState.Loading
      val queryBitmap = withContext(Dispatchers.IO) {
        PetSimilarityService.decodePostBitmap(post)
      }
      if (queryBitmap == null) {
        _detailSimilarState.value = SimilarityUiState.Idle
        return@launch
      }

      try {
        val result = PetSimilarityService.findSimilarPosts(
          queryBitmap = queryBitmap,
          queryCategory = post.postCategory,
          queryAnimalType = post.animalKind,
          queryTitle = post.title,
          queryDescription = post.description,
          candidates = candidates,
        )
        result.fold(
          onSuccess = { outcome ->
            val success = SimilarityUiState.Success(
              matches = outcome.matches,
              evaluatedCandidateCount = outcome.evaluatedCandidateCount,
            )
            if (detailSimilarityCache.size >= 24) {
              val oldestKey = detailSimilarityCache.keys.firstOrNull()
              if (oldestKey != null) detailSimilarityCache.remove(oldestKey)
            }
            detailSimilarityCache[cacheKey] = success
            _detailSimilarState.value = success
          },
          onFailure = { err ->
            _detailSimilarState.value = SimilarityUiState.Error(
              err.localizedMessage ?: "No se pudieron comparar las fotos con IA."
            )
          },
        )
      } finally {
        runCatching {
          if (!queryBitmap.isRecycled) queryBitmap.recycle()
        }
      }
    }
  }
}
