package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BlockedUser
import com.example.data.model.DirectChat
import com.example.data.model.DirectMessage
import com.example.data.model.UserQuickProfileTarget
import com.example.data.model.UserReportReason
import com.example.data.repository.DirectChatRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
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

data class DirectChatUiState(
  val chatsState: UiState<List<DirectChat>> = UiState.Loading,
  val activeChat: DirectChat? = null,
  val blockedUsers: List<BlockedUser> = emptyList(),
  val quickProfileTarget: UserQuickProfileTarget? = null,
  val isOpeningChat: Boolean = false,
  val isSendingMessage: Boolean = false,
  val isUpdatingSafety: Boolean = false,
  val bannerMessage: String? = null,
) {
  val blockedUserIds: Set<String>
    get() = blockedUsers.map { it.blockedUserId }.toSet()

  val visibleChats: List<DirectChat>
    get() {
      val list = (chatsState as? UiState.Success)?.data ?: return emptyList()
      return list
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class DirectChatViewModel(
  private val repository: DirectChatRepository,
  private val currentUserId: String,
) : ViewModel() {

  private val _activeChat = MutableStateFlow<DirectChat?>(null)
  private val _quickProfileTarget = MutableStateFlow<UserQuickProfileTarget?>(null)
  private val _isOpeningChat = MutableStateFlow(false)
  private val _isSendingMessage = MutableStateFlow(false)
  private val _isUpdatingSafety = MutableStateFlow(false)
  private val _bannerMessage = MutableStateFlow<String?>(null)

  private val directChatsFlow: StateFlow<UiState<List<DirectChat>>> =
    repository
      .observeMyDirectChats(currentUserId)
      .map<List<DirectChat>, UiState<List<DirectChat>>> { chats ->
        val activeId = _activeChat.value?.id
        if (activeId != null) {
          val refreshed = chats.firstOrNull { it.id == activeId }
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

  private val blockedUsersFlow: StateFlow<List<BlockedUser>> =
    repository
      .observeBlockedUsers(currentUserId)
      .catch { emit(emptyList()) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList(),
      )

  private val flagsFlow = combine(
    _isOpeningChat,
    _isSendingMessage,
    _isUpdatingSafety,
    _bannerMessage,
  ) { opening, sending, updatingSafety, banner ->
    FlagsBundle(opening, sending, updatingSafety, banner)
  }

  val uiState: StateFlow<DirectChatUiState> =
    combine(
      directChatsFlow,
      _activeChat,
      blockedUsersFlow,
      _quickProfileTarget,
      flagsFlow,
    ) { chatsState, activeChat, blocked, quickTarget, flags ->
      DirectChatUiState(
        chatsState = chatsState,
        activeChat = activeChat,
        blockedUsers = blocked,
        quickProfileTarget = quickTarget,
        isOpeningChat = flags.isOpeningChat,
        isSendingMessage = flags.isSendingMessage,
        isUpdatingSafety = flags.isUpdatingSafety,
        bannerMessage = flags.bannerMessage,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = DirectChatUiState(),
    )

  private data class FlagsBundle(
    val isOpeningChat: Boolean,
    val isSendingMessage: Boolean,
    val isUpdatingSafety: Boolean,
    val bannerMessage: String?,
  )

  val activeMessages: StateFlow<UiState<List<DirectMessage>>> =
    _activeChat
      .flatMapLatest { chat ->
        if (chat == null) {
          flowOf(UiState.Success(emptyList()))
        } else {
          repository
            .observeDirectMessages(chat.id, currentUserId)
            .map<List<DirectMessage>, UiState<List<DirectMessage>>> { UiState.Success(it) }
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

  fun openUserQuickProfile(
    userId: String,
    fallbackName: String,
    fallbackPhotoUrl: String? = null,
  ) {
    val cleanId = userId.trim()
    if (cleanId.isEmpty()) return
    val initialName = fallbackName.trim().ifBlank { "Usuario" }
    val selfPhoto = if (cleanId == currentUserId && fallbackPhotoUrl.isNullOrBlank()) {
      Firebase.auth.currentUser?.photoUrl?.toString()
    } else {
      fallbackPhotoUrl
    }
    _quickProfileTarget.value = UserQuickProfileTarget(
      userId = cleanId,
      displayName = initialName,
      photoUrl = selfPhoto,
      isLoadingPhoto = true,
    )
    viewModelScope.launch {
      val result = repository.fetchPublicProfile(cleanId)
      val currentTarget = _quickProfileTarget.value ?: return@launch
      if (currentTarget.userId != cleanId) return@launch
      val publicProfile = result.getOrNull()
      _quickProfileTarget.value = currentTarget.copy(
        displayName = publicProfile?.displayName?.takeIf { it.isNotBlank() } ?: currentTarget.displayName,
        photoUrl = publicProfile?.photoUrl?.takeIf { it.isNotBlank() } ?: currentTarget.photoUrl,
        isLoadingPhoto = false,
      )
    }
  }

  fun dismissQuickProfile() {
    _quickProfileTarget.value = null
  }

  fun startPrivateChatWithUser(
    targetUserId: String,
    targetUserName: String,
    targetPhotoUrl: String? = null,
    onOpened: (DirectChat) -> Unit,
  ) {
    if (targetUserId == currentUserId) {
      _bannerMessage.value = "No puedes enviarte mensajes privados a ti mismo."
      return
    }
    if (targetUserId in uiState.value.blockedUserIds) {
      _bannerMessage.value = "Desbloquea primero a $targetUserName para enviarle mensajes."
      return
    }
    viewModelScope.launch {
      _isOpeningChat.value = true
      val result = repository.ensureDirectChat(targetUserId, targetUserName, targetPhotoUrl)
      _isOpeningChat.value = false
      result.fold(
        onSuccess = { chat ->
          _quickProfileTarget.value = null
          _activeChat.value = chat
          onOpened(chat)
        },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudo abrir el chat privado."
        },
      )
    }
  }

  fun openChat(chat: DirectChat) {
    _activeChat.value = chat
  }

  fun closeChat() {
    _activeChat.value = null
  }

  fun sendMessage(text: String, onSuccess: () -> Unit) {
    val chat = _activeChat.value ?: return
    val clean = text.trim()
    if (clean.isEmpty()) return
    val otherId = chat.otherParticipantId(currentUserId)
    if (otherId in uiState.value.blockedUserIds) {
      _bannerMessage.value = "Desbloquea a este usuario para volver a enviar mensajes."
      return
    }
    viewModelScope.launch {
      _isSendingMessage.value = true
      val result = repository.sendDirectMessage(chat, clean)
      _isSendingMessage.value = false
      result.fold(
        onSuccess = { onSuccess() },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudo enviar el mensaje privado."
        },
      )
    }
  }

  fun blockUser(
    targetUserId: String,
    targetUserName: String,
    onCompleted: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isUpdatingSafety.value = true
      val result = repository.blockUser(targetUserId, targetUserName)
      _isUpdatingSafety.value = false
      result.fold(
        onSuccess = {
          _bannerMessage.value = "Has bloqueado a $targetUserName. No podrán enviarse mensajes."
          onCompleted()
        },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudo bloquear al usuario."
        },
      )
    }
  }

  fun unblockUser(
    targetUserId: String,
    targetUserName: String,
  ) {
    viewModelScope.launch {
      _isUpdatingSafety.value = true
      val result = repository.unblockUser(targetUserId)
      _isUpdatingSafety.value = false
      result.fold(
        onSuccess = {
          _bannerMessage.value = "Desbloqueaste a $targetUserName."
        },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudo desbloquear al usuario."
        },
      )
    }
  }

  fun reportUserOrMessage(
    reportedUserId: String,
    reportedUserName: String,
    reason: UserReportReason,
    details: String?,
    alsoBlock: Boolean,
    chatId: String? = null,
    messageId: String? = null,
    messageExcerpt: String? = null,
    onCompleted: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isUpdatingSafety.value = true
      val result = repository.reportUserOrMessage(
        reportedUserId = reportedUserId,
        reportedUserName = reportedUserName,
        reason = reason,
        details = details,
        chatId = chatId,
        messageId = messageId,
        messageExcerpt = messageExcerpt,
      )
      if (result.isSuccess && alsoBlock && reportedUserId !in uiState.value.blockedUserIds) {
        repository.blockUser(reportedUserId, reportedUserName)
      }
      _isUpdatingSafety.value = false
      result.fold(
        onSuccess = {
          _bannerMessage.value = if (alsoBlock) {
            "Denuncia enviada y usuario bloqueado."
          } else {
            "Denuncia registrada. Nuestro equipo revisará el caso."
          }
          onCompleted()
        },
        onFailure = { err ->
          _bannerMessage.value = err.localizedMessage ?: "No se pudo enviar la denuncia."
        },
      )
    }
  }

  fun clearBanner() {
    _bannerMessage.value = null
  }
}
