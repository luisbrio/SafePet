package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkChatUnread
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AdoptionChat
import com.example.data.model.AdoptionMessage
import com.example.data.model.AdoptionPost
import com.example.data.model.DirectChat
import com.example.ui.components.UserAvatarImage
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.CoralDeepInk
import com.example.ui.theme.CoralPastelContainer
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CreamCanvas
import com.example.ui.theme.DeepCharcoalInk
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.MintDeepInk
import com.example.ui.theme.MintPastelContainer
import com.example.ui.theme.RoseDeepInk
import com.example.ui.theme.RosePastelContainer
import com.example.ui.theme.SoftClayOutline
import com.example.ui.theme.WarmBlushSurface
import com.example.ui.theme.WarmTaupe
import com.example.ui.viewmodel.UiState

private enum class InboxFilterMode {
  ALL,
  DIRECT,
  ADOPTION,
}

@Composable
fun AdoptionChatsInboxScreen(
  chatsState: UiState<List<AdoptionChat>>,
  allAdoptions: List<AdoptionPost>,
  currentUserId: String,
  onOpenChat: (AdoptionChat) -> Unit,
  directChatsState: UiState<List<DirectChat>> = UiState.Success(emptyList()),
  blockedUserIds: Set<String> = emptySet(),
  blockedCount: Int = blockedUserIds.size,
  onOpenDirectChat: (DirectChat) -> Unit = {},
  onOpenBlockedUsers: (() -> Unit)? = null,
  onBack: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  if (onBack != null) {
    BackHandler { onBack() }
  }
  var filterMode by remember { mutableStateOf(InboxFilterMode.ALL) }
  val adoptionsById = remember(allAdoptions) { allAdoptions.associateBy { it.id } }

  val visibleAdoptionChats = remember(chatsState, blockedUserIds) {
    (chatsState as? UiState.Success)?.data.orEmpty().filter { chat ->
      val otherId = if (chat.ownerId == currentUserId) chat.adopterId else chat.ownerId
      otherId !in blockedUserIds
    }
  }
  val visibleDirectChats = remember(directChatsState, blockedUserIds) {
    (directChatsState as? UiState.Success)?.data.orEmpty().filter { chat ->
      chat.otherParticipantId(currentUserId) !in blockedUserIds
    }
  }
  val isLoading = chatsState is UiState.Loading && directChatsState is UiState.Loading

  Surface(
    color = CreamCanvas,
    modifier = modifier.fillMaxSize(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
    ) {
      Surface(
        color = Color.White,
        shape = RoundedCornerShape(26.dp),
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, SoftClayOutline),
        modifier = Modifier
          .padding(horizontal = 16.dp, vertical = 10.dp)
          .fillMaxWidth()
          .widthIn(max = 680.dp)
          .align(Alignment.CenterHorizontally),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
          if (onBack != null) {
            IconButton(
              onClick = onBack,
              modifier = Modifier.testTag("inbox_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Volver",
                tint = DeepCharcoalInk,
              )
            }
          }
          Surface(
            color = CoralPastelContainer,
            shape = CircleShape,
            modifier = Modifier.size(40.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = CoralDeepInk,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Mensajes privados",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = DeepCharcoalInk,
            )
            Text(
              text = "Solo texto • Sin imágenes ni videos",
              style = MaterialTheme.typography.labelSmall,
              color = WarmTaupe,
            )
          }
          if (onOpenBlockedUsers != null) {
            TextButton(
              onClick = onOpenBlockedUsers,
              modifier = Modifier.testTag("inbox_blocked_users_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Block,
                contentDescription = null,
                tint = if (blockedCount > 0) MaterialTheme.colorScheme.error else WarmTaupe,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = if (blockedCount > 0) "Bloqueados ($blockedCount)" else "Bloqueados",
                color = if (blockedCount > 0) MaterialTheme.colorScheme.error else WarmTaupe,
                style = MaterialTheme.typography.labelMedium,
              )
            }
          }
        }
      }

      // Filter chips: Todos | Directos | Adopciones
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 4.dp),
      ) {
        FilterChip(
          selected = filterMode == InboxFilterMode.ALL,
          onClick = { filterMode = InboxFilterMode.ALL },
          label = { Text("Todos") },
          colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.White,
            labelColor = EspressoInk,
            selectedContainerColor = CoralPastelContainer,
            selectedLabelColor = CoralDeepInk,
          ),
        )
        FilterChip(
          selected = filterMode == InboxFilterMode.DIRECT,
          onClick = { filterMode = InboxFilterMode.DIRECT },
          label = { Text("Directos (${visibleDirectChats.size})") },
          colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.White,
            labelColor = EspressoInk,
            selectedContainerColor = MintPastelContainer,
            selectedLabelColor = MintDeepInk,
          ),
        )
        FilterChip(
          selected = filterMode == InboxFilterMode.ADOPTION,
          onClick = { filterMode = InboxFilterMode.ADOPTION },
          label = { Text("Adopción (${visibleAdoptionChats.size})") },
          colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.White,
            labelColor = EspressoInk,
            selectedContainerColor = MintPastelContainer,
            selectedLabelColor = MintDeepInk,
          ),
        )
      }

      val shownDirect = if (filterMode == InboxFilterMode.ADOPTION) emptyList() else visibleDirectChats
      val shownAdoption = if (filterMode == InboxFilterMode.DIRECT) emptyList() else visibleAdoptionChats

      if (isLoading) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        ) {
          CircularProgressIndicator()
        }
      } else if (shownDirect.isEmpty() && shownAdoption.isEmpty()) {
        val errorMsg = (chatsState as? UiState.Error)?.message ?: (directChatsState as? UiState.Error)?.message
        if (errorMsg != null) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .padding(24.dp),
          ) {
            Text(
              text = errorMsg,
              color = MaterialTheme.colorScheme.error,
              textAlign = TextAlign.Center,
            )
          }
        } else {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .padding(32.dp),
          ) {
            Surface(
              color = WarmBlushSurface,
              shape = CircleShape,
              modifier = Modifier.size(84.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.MarkChatUnread,
                  contentDescription = null,
                  tint = CoralPrimary,
                  modifier = Modifier.size(38.dp),
                )
              }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
              text = "Aún no tienes chats privados",
              style = MaterialTheme.typography.titleLarge,
              color = DeepCharcoalInk,
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "Toca el nombre de cualquier usuario en una publicación o comentario para enviarle un mensaje privado de texto.",
              style = MaterialTheme.typography.bodyMedium,
              color = WarmTaupe,
              textAlign = TextAlign.Center,
            )
          }
        }
      } else {
        LazyColumn(
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .testTag("adoption_chats_list"),
        ) {
          items(shownDirect, key = { "dm_${it.id}" }) { chat ->
            val otherName = chat.otherParticipantName(currentUserId).ifBlank { "Usuario" }
            val otherPhoto = chat.otherParticipantPhotoUrl(currentUserId)
            Surface(
              color = Color.White,
              shape = RoundedCornerShape(20.dp),
              border = BorderStroke(1.dp, SoftClayOutline),
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenDirectChat(chat) }
                .testTag("direct_chat_item_${chat.id}"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(14.dp),
              ) {
                UserAvatarImage(
                  displayName = otherName,
                  photoUrl = otherPhoto,
                  size = 52.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Text(
                      text = otherName,
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                      color = DeepCharcoalInk,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = formatRelativeTime(chat.updatedAt ?: chat.createdAt),
                      style = MaterialTheme.typography.labelSmall,
                      color = WarmTaupe,
                    )
                  }
                  Surface(
                    color = CoralPastelContainer,
                    shape = RoundedCornerShape(50),
                  ) {
                    Text(
                      text = "Mensaje privado • Solo texto",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = CoralDeepInk,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                  }
                  Text(
                    text = chat.lastMessage.ifBlank { "Conversación iniciada • Toca para escribir" },
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmTaupe,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }

          items(shownAdoption, key = { "adopt_${it.id}" }) { chat ->
            val isOwner = chat.ownerId == currentUserId
            val otherName = if (isOwner) chat.adopterName else chat.ownerName
            val roleBadge = if (isOwner) "Interesado/a" else "Publicador/a"
            val linkedAdoption = adoptionsById[chat.adoptionId]

            Surface(
              color = Color.White,
              shape = RoundedCornerShape(20.dp),
              border = BorderStroke(1.dp, SoftClayOutline),
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenChat(chat) }
                .testTag("adoption_chat_item_${chat.id}"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(14.dp),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(WarmBlushSurface),
                ) {
                  if (linkedAdoption != null && linkedAdoption.photoBase64.isNotBlank()) {
                    AdoptionPhotoImage(
                      photoBase64 = linkedAdoption.photoBase64,
                      contentDescription = chat.petName,
                      modifier = Modifier.fillMaxSize(),
                    )
                  } else {
                    Icon(
                      imageVector = Icons.Rounded.Pets,
                      contentDescription = null,
                      tint = CoralPrimary,
                    )
                  }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Text(
                      text = otherName.ifBlank { "Usuario" },
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                      color = DeepCharcoalInk,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = formatRelativeTime(chat.updatedAt ?: chat.createdAt),
                      style = MaterialTheme.typography.labelSmall,
                      color = WarmTaupe,
                    )
                  }

                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Surface(
                      color = MintPastelContainer,
                      shape = RoundedCornerShape(50),
                    ) {
                      Text(
                        text = chat.petName,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MintDeepInk,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                      )
                    }
                    Text(
                      text = roleBadge,
                      style = MaterialTheme.typography.labelSmall,
                      color = WarmTaupe,
                    )
                  }

                  Text(
                    text = chat.lastMessage.ifBlank { "Conversación iniciada • Toca para escribir" },
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmTaupe,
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

@Composable
fun AdoptionChatThreadScreen(
  chat: AdoptionChat,
  linkedAdoption: AdoptionPost?,
  currentUserId: String,
  messagesState: UiState<List<AdoptionMessage>>,
  isSending: Boolean,
  isBlockedByMe: Boolean = false,
  isUpdatingSafety: Boolean = false,
  onSendMessage: (String, onSuccess: () -> Unit) -> Unit,
  onOpenPetDetail: (() -> Unit)? = null,
  onOpenOtherProfile: (() -> Unit)? = null,
  onRequestBlockUser: (() -> Unit)? = null,
  onUnblockUser: (() -> Unit)? = null,
  onRequestReportUser: (() -> Unit)? = null,
  onRequestReportMessage: ((AdoptionMessage) -> Unit)? = null,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }

  var messageText by remember { mutableStateOf("") }
  val listState = rememberLazyListState()
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val isOwner = chat.ownerId == currentUserId
  val counterpartyName = if (isOwner) chat.adopterName else chat.ownerName

  LaunchedEffect(messagesState) {
    val count = (messagesState as? UiState.Success)?.data?.size ?: 0
    if (count > 0) {
      listState.animateScrollToItem(count - 1)
    }
  }

  Surface(
    color = CreamCanvas,
    modifier = Modifier
      .fillMaxSize()
      .imePadding(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
    ) {
      // Top chat header
      Surface(
        color = Color.White,
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 8.dp),
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("close_chat_thread_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Volver a mensajes",
              tint = DeepCharcoalInk,
            )
          }

          if (linkedAdoption != null && linkedAdoption.photoBase64.isNotBlank()) {
            AdoptionPhotoImage(
              photoBase64 = linkedAdoption.photoBase64,
              contentDescription = chat.petName,
              modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .then(
                  if (onOpenPetDetail != null) Modifier.clickable { onOpenPetDetail() }
                  else Modifier
                ),
            )
            Spacer(modifier = Modifier.width(10.dp))
          }

          Column(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(12.dp))
              .then(
                if (onOpenOtherProfile != null) Modifier.clickable { onOpenOtherProfile() }
                else Modifier
              )
              .padding(horizontal = 4.dp, vertical = 2.dp),
          ) {
            Text(
              text = counterpartyName.ifBlank { "Usuario" },
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = DeepCharcoalInk,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MintDeepInk,
                modifier = Modifier.size(12.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "Adopción de ${chat.petName} • Solo texto",
                style = MaterialTheme.typography.labelSmall,
                color = WarmTaupe,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          if (onRequestBlockUser != null && onUnblockUser != null) {
            IconButton(
              onClick = if (isBlockedByMe) onUnblockUser else onRequestBlockUser,
              enabled = !isUpdatingSafety,
              modifier = Modifier.testTag("adoption_chat_block_user_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Block,
                contentDescription = if (isBlockedByMe) "Desbloquear usuario" else "Bloquear usuario",
                tint = if (isBlockedByMe) CoralPrimary else EspressoInk,
              )
            }
          }

          if (onRequestReportUser != null) {
            IconButton(
              onClick = onRequestReportUser,
              enabled = !isUpdatingSafety,
              modifier = Modifier.testTag("adoption_chat_report_user_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Flag,
                contentDescription = "Denunciar usuario",
                tint = MaterialTheme.colorScheme.error,
              )
            }
          }
        }
      }

      // Text-only safety notice
      Surface(
        color = MintPastelContainer,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = MintDeepInk,
            modifier = Modifier.size(13.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Chat solo de texto: no se permite enviar imágenes ni videos.",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = MintDeepInk,
            textAlign = TextAlign.Center,
          )
        }
      }

      // Messages feed
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
      ) {
        when (messagesState) {
          is UiState.Loading -> {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
          }
          is UiState.Error -> {
            Text(
              text = messagesState.message,
              color = MaterialTheme.colorScheme.error,
              modifier = Modifier
                .align(Alignment.Center)
                .padding(24.dp),
            )
          }
          is UiState.Success -> {
            if (messagesState.data.isEmpty()) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                  .fillMaxSize()
                  .padding(28.dp),
              ) {
                Surface(
                  color = MintPastelContainer,
                  shape = RoundedCornerShape(18.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Lock,
                      contentDescription = null,
                      tint = MintDeepInk,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = "Chat privado entre ustedes dos sobre ${chat.petName}.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MintDeepInk,
                    )
                  }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                  text = "Envía el primer mensaje de texto para coordinar una visita o hacer preguntas.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = WarmTaupe,
                  textAlign = TextAlign.Center,
                )
              }
            } else {
              LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                  .fillMaxSize()
                  .testTag("chat_messages_list"),
              ) {
                items(messagesState.data, key = { it.id }) { msg ->
                  val isMine = msg.senderId == currentUserId
                  ChatMessageBubble(
                    message = msg,
                    isMine = isMine,
                    onReportMessage = onRequestReportMessage?.let { cb -> { cb(msg) } },
                  )
                }
              }
            }
          }
        }
      }

      // Bottom composer (strictly text-only, or unblock banner if blocked)
      if (isBlockedByMe && onUnblockUser != null) {
        Surface(
          color = RosePastelContainer,
          shadowElevation = 6.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 14.dp),
          ) {
            Text(
              text = "Bloqueaste a ${counterpartyName.ifBlank { "este usuario" }}. No podrán enviarse mensajes privados.",
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
              color = RoseDeepInk,
              textAlign = TextAlign.Center,
            )
            OutlinedButton(
              onClick = onUnblockUser,
              enabled = !isUpdatingSafety,
              shape = RoundedCornerShape(50),
              border = BorderStroke(1.dp, RoseDeepInk.copy(alpha = 0.5f)),
            ) {
              Text("Desbloquear usuario", color = RoseDeepInk)
            }
          }
        }
      } else {
        Surface(
          color = Color.White,
          shadowElevation = 8.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 10.dp),
          ) {
            OutlinedTextField(
              value = messageText,
              onValueChange = { if (it.length <= 1000) messageText = it },
              placeholder = { Text("Escribe un mensaje de texto...", color = WarmTaupe) },
              maxLines = 4,
              shape = RoundedCornerShape(24.dp),
              colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CreamCanvas,
                unfocusedContainerColor = CreamCanvas,
                focusedTextColor = EspressoInk,
                unfocusedTextColor = EspressoInk,
                cursorColor = CoralPrimary,
              ),
              modifier = Modifier
                .weight(1f)
                .testTag("chat_message_input"),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
              color = if (messageText.isNotBlank()) CoralPrimary else CoralPastelContainer,
              shape = CircleShape,
              modifier = Modifier.size(48.dp),
            ) {
              IconButton(
                onClick = {
                  focusManager.clearFocus(force = true)
                  keyboardController?.hide()
                  onSendMessage(messageText) { messageText = "" }
                },
                enabled = messageText.isNotBlank() && !isSending,
                modifier = Modifier.testTag("send_chat_message_button"),
              ) {
                if (isSending) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Color.White,
                    strokeWidth = 2.dp,
                  )
                } else {
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Enviar mensaje privado",
                    tint = if (messageText.isNotBlank()) Color.White else CoralDeepInk,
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

@Composable
private fun ChatMessageBubble(
  message: AdoptionMessage,
  isMine: Boolean,
  onReportMessage: (() -> Unit)? = null,
) {
  Column(
    horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.Bottom,
      horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Surface(
        color = if (isMine) CoralPrimary else Color.White,
        shape = RoundedCornerShape(
          topStart = 20.dp,
          topEnd = 20.dp,
          bottomStart = if (isMine) 20.dp else 6.dp,
          bottomEnd = if (isMine) 6.dp else 20.dp,
        ),
        border = if (isMine) null else BorderStroke(1.dp, SoftClayOutline),
        modifier = Modifier.widthIn(max = 290.dp),
      ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
          Text(
            text = message.text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isMine) Color.White else EspressoInk,
          )
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = formatRelativeTime(message.createdAt),
            style = MaterialTheme.typography.labelSmall,
            color = if (isMine) Color.White.copy(alpha = 0.84f) else WarmTaupe,
          )
        }
      }
      if (!isMine && onReportMessage != null) {
        IconButton(
          onClick = onReportMessage,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("report_adoption_message_${message.id}"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Flag,
            contentDescription = "Denunciar este mensaje",
            tint = WarmTaupe,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}
