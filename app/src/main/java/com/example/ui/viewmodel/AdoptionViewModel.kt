package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdoptionAnimalType
import com.example.data.model.AdoptionChat
import com.example.data.model.AdoptionComment
import com.example.data.model.AdoptionFilterState
import com.example.data.model.AdoptionMessage
import com.example.data.model.AdoptionPost
import com.example.data.model.PetAgeGroup
import com.example.data.model.PetSex
import com.example.data.model.PetSize
import com.example.data.model.ReportReason
import com.example.data.repository.AdoptionRepository
import com.example.util.GeoPointData
import com.example.util.LocationHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AdoptionUiState(
  val adoptionsState: UiState<List<AdoptionPost>> = UiState.Loading,
  val filters: AdoptionFilterState = AdoptionFilterState(),
  val isFeedLayout: Boolean = false,
  val userLocation: GeoPointData? = null,
  val selectedAdoptionId: String? = null,
  val chatsState: UiState<List<AdoptionChat>> = UiState.Loading,
  val activeChat: AdoptionChat? = null,
  val reportedAdoptionIds: Set<String> = emptySet(),
  val isPublishing: Boolean = false,
  val isSubmittingComment: Boolean = false,
  val isOpeningChat: Boolean = false,
  val isSendingMessage: Boolean = false,
  val bannerMessage: String? = null,
) {
  fun distanceKmFor(post: AdoptionPost): Double? {
    val loc = userLocation ?: return null
    return LocationHelper.distanceKm(loc.latitude, loc.longitude, post.latitude, post.longitude)
  }

  val filteredAdoptions: List<AdoptionPost>
    get() {
      val list = (adoptionsState as? UiState.Success)?.data ?: return emptyList()
      val loc = userLocation
      return list
        .filter { post ->
          (filters.showAdopted || post.status == "available") &&
            (filters.animalType == null || post.animalKind == filters.animalType) &&
            (filters.sex == null || post.petSex == filters.sex) &&
            (filters.ageGroup == null || post.petAgeGroup == filters.ageGroup) &&
            (filters.size == null || post.petSize == filters.size) &&
            (!filters.onlyVaccinated || post.vaccinated) &&
            (!filters.onlySterilized || post.sterilized)
        }
        .sortedWith(
          Comparator { a, b ->
            if (loc != null) {
              val distA = LocationHelper.distanceKm(loc.latitude, loc.longitude, a.latitude, a.longitude)
              val distB = LocationHelper.distanceKm(loc.latitude, loc.longitude, b.latitude, b.longitude)
              val distCmp = distA.compareTo(distB)
              if (distCmp != 0) return@Comparator distCmp
            }
            val timeA = a.createdAt?.toDate()?.time ?: 0L
            val timeB = b.createdAt?.toDate()?.time ?: 0L
            timeB.compareTo(timeA)
          }
        )
    }

  val allAdoptions: List<AdoptionPost>
    get() = (adoptionsState as? UiState.Success)?.data.orEmpty()

  val selectedAdoption: AdoptionPost?
    get() = allAdoptions.firstOrNull { it.id == selectedAdoptionId }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AdoptionViewModel(
  private val repository: AdoptionRepository,
  private val currentUserId: String,
) : ViewModel() {

  private val _filters = MutableStateFlow(AdoptionFilterState())
  private val _isFeedLayout = MutableStateFlow(false)
  private val _userLocation = MutableStateFlow<GeoPointData?>(null)
  private val _selectedAdoptionId = MutableStateFlow<String?>(null)
  private val _activeChat = MutableStateFlow<AdoptionChat?>(null)
  private val _isPublishing = MutableStateFlow(false)
  private val _isSubmittingComment = MutableStateFlow(false)
  private val _isOpeningChat = MutableStateFlow(false)
  private val _isSendingMessage = MutableStateFlow(false)
  private val _bannerMessage = MutableStateFlow<String?>(null)

  private val adoptionsFlow: StateFlow<UiState<List<AdoptionPost>>> =
    repository
      .observeAdoptions()
      .map<List<AdoptionPost>, UiState<List<AdoptionPost>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emit(
          UiState.Error(
            (firestoreError ?: error).localizedMessage
              ?: "No se pudo cargar la galería de adopciones."
          )
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  private val chatsFlow: StateFlow<UiState<List<AdoptionChat>>> =
    repository
      .observeMyAdoptionChats(currentUserId)
      .map<List<AdoptionChat>, UiState<List<AdoptionChat>>> { chats ->
        val currentActiveId = _activeChat.value?.id
        if (currentActiveId != null) {
          val refreshed = chats.firstOrNull { it.id == currentActiveId }
          if (refreshed != null) {
            _activeChat.value = refreshed
          }
        }
        UiState.Success(chats)
      }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emit(
          UiState.Error(
            (firestoreError ?: error).localizedMessage
              ?: "No se pudieron cargar los mensajes privados."
          )
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  private val reportedAdoptionIdsFlow: StateFlow<Set<String>> =
    repository
      .observeMyReportedAdoptionIds(currentUserId)
      .catch { emit(emptySet()) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptySet(),
      )

  private val primaryUiFlow = combine(
    adoptionsFlow,
    _filters,
    _isFeedLayout,
    _userLocation,
    _selectedAdoptionId,
    chatsFlow,
    _activeChat,
    reportedAdoptionIdsFlow,
  ) { values ->
    @Suppress("UNCHECKED_CAST")
    AdoptionUiState(
      adoptionsState = values[0] as UiState<List<AdoptionPost>>,
      filters = values[1] as AdoptionFilterState,
      isFeedLayout = values[2] as Boolean,
      userLocation = values[3] as GeoPointData?,
      selectedAdoptionId = values[4] as String?,
      chatsState = values[5] as UiState<List<AdoptionChat>>,
      activeChat = values[6] as AdoptionChat?,
      reportedAdoptionIds = values[7] as Set<String>,
    )
  }

  private val actionFlagsFlow = combine(
    _isPublishing,
    _isSubmittingComment,
    _isOpeningChat,
    _isSendingMessage,
    _bannerMessage,
  ) { publishing, commenting, openingChat, sendingMsg, banner ->
    ActionFlagsBundle(publishing, commenting, openingChat, sendingMsg, banner)
  }

  val uiState: StateFlow<AdoptionUiState> =
    combine(primaryUiFlow, actionFlagsFlow) { primary, flags ->
      primary.copy(
        isPublishing = flags.isPublishing,
        isSubmittingComment = flags.isSubmittingComment,
        isOpeningChat = flags.isOpeningChat,
        isSendingMessage = flags.isSendingMessage,
        bannerMessage = flags.bannerMessage,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = AdoptionUiState(),
    )

  private data class ActionFlagsBundle(
    val isPublishing: Boolean,
    val isSubmittingComment: Boolean,
    val isOpeningChat: Boolean,
    val isSendingMessage: Boolean,
    val bannerMessage: String?,
  )

  val activeComments: StateFlow<UiState<List<AdoptionComment>>> =
    _selectedAdoptionId
      .flatMapLatest { adoptionId ->
        if (adoptionId.isNullOrBlank()) {
          flowOf(UiState.Success(emptyList()))
        } else {
          repository
            .observeAdoptionComments(adoptionId)
            .map<List<AdoptionComment>, UiState<List<AdoptionComment>>> { UiState.Success(it) }
            .catch { error ->
              val firestoreError =
                generateSequence(error) { it.cause }
                  .filterIsInstance<FirebaseFirestoreException>()
                  .firstOrNull()
              if (firestoreError == null && error is CancellationException) throw error
              emit(
                UiState.Error(
                  (firestoreError ?: error).localizedMessage
                    ?: "Error cargando comentarios."
                )
              )
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  val activeMessages: StateFlow<UiState<List<AdoptionMessage>>> =
    _activeChat
      .flatMapLatest { chat ->
        if (chat == null) {
          flowOf(UiState.Success(emptyList()))
        } else {
          repository
            .observeChatMessages(chat.id, currentUserId)
            .map<List<AdoptionMessage>, UiState<List<AdoptionMessage>>> { UiState.Success(it) }
            .catch { error ->
              val firestoreError =
                generateSequence(error) { it.cause }
                  .filterIsInstance<FirebaseFirestoreException>()
                  .firstOrNull()
              if (firestoreError == null && error is CancellationException) throw error
              emit(
                UiState.Error(
                  (firestoreError ?: error).localizedMessage
                    ?: "No se pudieron cargar los mensajes."
                )
              )
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  fun updateUserLocation(location: GeoPointData?) {
    if (location != null) {
      _userLocation.value = location
    }
  }

  fun setAnimalFilter(animalType: AdoptionAnimalType?) {
    _filters.value = _filters.value.copy(animalType = animalType)
  }

  fun updateFilters(transform: (AdoptionFilterState) -> AdoptionFilterState) {
    _filters.value = transform(_filters.value)
  }

  fun resetFilters() {
    _filters.value = AdoptionFilterState()
  }

  fun toggleGalleryLayout() {
    _isFeedLayout.value = !_isFeedLayout.value
  }

  fun selectAdoption(adoptionId: String?) {
    _selectedAdoptionId.value = adoptionId
  }

  fun publishAdoption(
    petName: String,
    animalType: AdoptionAnimalType,
    sex: PetSex,
    ageGroup: PetAgeGroup,
    size: PetSize,
    breed: String?,
    description: String,
    vaccinated: Boolean,
    sterilized: Boolean,
    latitude: Double,
    longitude: Double,
    locationLabel: String,
    isManualLocation: Boolean,
    photoBase64: String,
    onSuccess: (String) -> Unit,
  ) {
    viewModelScope.launch {
      _isPublishing.value = true
      val result = repository.createAdoption(
        petName = petName,
        animalType = animalType,
        sex = sex,
        ageGroup = ageGroup,
        size = size,
        breed = breed,
        description = description,
        vaccinated = vaccinated,
        sterilized = sterilized,
        latitude = latitude,
        longitude = longitude,
        locationLabel = locationLabel,
        isManualLocation = isManualLocation,
        photoBase64 = photoBase64,
      )
      _isPublishing.value = false
      result.fold(
        onSuccess = { id ->
          _selectedAdoptionId.value = id
          _bannerMessage.value = "¡Publicación de adopción creada!"
          onSuccess(id)
        },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudo publicar la adopción."
        },
      )
    }
  }

  fun updateAdoption(
    adoptionId: String,
    petName: String,
    animalType: AdoptionAnimalType,
    sex: PetSex,
    ageGroup: PetAgeGroup,
    size: PetSize,
    breed: String?,
    description: String,
    vaccinated: Boolean,
    sterilized: Boolean,
    status: String,
    latitude: Double,
    longitude: Double,
    locationLabel: String,
    isManualLocation: Boolean,
    photoBase64: String,
    onSuccess: () -> Unit,
  ) {
    viewModelScope.launch {
      _isPublishing.value = true
      val result = repository.updateAdoption(
        adoptionId = adoptionId,
        petName = petName,
        animalType = animalType,
        sex = sex,
        ageGroup = ageGroup,
        size = size,
        breed = breed,
        description = description,
        vaccinated = vaccinated,
        sterilized = sterilized,
        status = status,
        latitude = latitude,
        longitude = longitude,
        locationLabel = locationLabel,
        isManualLocation = isManualLocation,
        photoBase64 = photoBase64,
      )
      _isPublishing.value = false
      result.fold(
        onSuccess = {
          _selectedAdoptionId.value = adoptionId
          _bannerMessage.value = "Publicación de adopción actualizada."
          onSuccess()
        },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudieron guardar los cambios."
        },
      )
    }
  }

  fun submitComment(adoption: AdoptionPost, text: String, onSuccess: () -> Unit) {
    val clean = text.trim()
    if (clean.isEmpty()) return
    viewModelScope.launch {
      _isSubmittingComment.value = true
      val result = repository.addAdoptionComment(adoption.id, adoption.status, clean)
      _isSubmittingComment.value = false
      result.fold(
        onSuccess = { onSuccess() },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudo enviar el comentario."
        },
      )
    }
  }

  fun markAsAdopted(adoptionId: String) {
    viewModelScope.launch {
      repository.markAsAdopted(adoptionId).fold(
        onSuccess = {
          _bannerMessage.value = "¡Qué gran noticia! Mascota marcada como adoptada."
        },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudo actualizar el estado."
        },
      )
    }
  }

  fun extendAdoptionExpiry(adoption: AdoptionPost) {
    viewModelScope.launch {
      repository.extendAdoptionExpiry(adoption).fold(
        onSuccess = {
          _bannerMessage.value = "Plazo de adopción extendido +7 días."
        },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudo extender la adopción."
        },
      )
    }
  }

  fun checkAdoptionLifecycle(context: android.content.Context, adoptions: List<AdoptionPost>) {
    viewModelScope.launch {
      repository.closeAndPurgeExpiredAdoptions(currentUserId, adoptions)
      com.example.util.NearbyNotificationManager.notifyIfExpiringPosts(
        context = context.applicationContext,
        currentUserId = currentUserId,
        posts = emptyList(),
        adoptions = adoptions,
      )
    }
  }

  fun deleteAdoption(adoptionId: String, onDeleted: () -> Unit) {
    viewModelScope.launch {
      repository.deleteAdoption(adoptionId).fold(
        onSuccess = {
          if (_selectedAdoptionId.value == adoptionId) {
            _selectedAdoptionId.value = null
          }
          _bannerMessage.value = "Publicación de adopción eliminada."
          onDeleted()
        },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudo eliminar la publicación."
        },
      )
    }
  }

  fun reportAdoption(
    adoptionId: String,
    reason: ReportReason,
    details: String?,
    onReported: () -> Unit,
  ) {
    viewModelScope.launch {
      repository.reportAdoption(adoptionId, reason, details).fold(
        onSuccess = { outcome ->
          if (outcome.movedToManualReview) {
            if (_selectedAdoptionId.value == adoptionId) {
              _selectedAdoptionId.value = null
            }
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

  fun startPrivateChatWithOwner(adoption: AdoptionPost, onOpened: (AdoptionChat) -> Unit) {
    viewModelScope.launch {
      _isOpeningChat.value = true
      val result = repository.ensureAdoptionChat(adoption)
      _isOpeningChat.value = false
      result.fold(
        onSuccess = { chat ->
          _activeChat.value = chat
          onOpened(chat)
        },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudo abrir el chat privado."
        },
      )
    }
  }

  fun openChat(chat: AdoptionChat) {
    _activeChat.value = chat
  }

  fun closeChat() {
    _activeChat.value = null
  }

  fun sendMessage(text: String, onSuccess: () -> Unit) {
    val chat = _activeChat.value ?: return
    val clean = text.trim()
    if (clean.isEmpty()) return
    viewModelScope.launch {
      _isSendingMessage.value = true
      val result = repository.sendChatMessage(chat, clean)
      _isSendingMessage.value = false
      result.fold(
        onSuccess = { onSuccess() },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudo enviar el mensaje privado."
        },
      )
    }
  }

  fun clearBanner() {
    _bannerMessage.value = null
  }
}
