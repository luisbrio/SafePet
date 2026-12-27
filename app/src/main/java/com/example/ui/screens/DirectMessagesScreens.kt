package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.model.DirectChat
import com.example.data.model.DirectMessage
import com.example.ui.components.UserAvatarImage
import com.example.ui.components.formatRelativeTime
import com.example.ui.viewmodel.UiState

@Composable
fun DirectChatThreadScreen(
  chat: DirectChat,
  currentUserId: String,
  messagesState: UiState<List<DirectMessage>>,
  isSending: Boolean,
  isBlockedByMe: Boolean,
  isUpdatingSafety: Boolean,
  onSendMessage: (String, onSuccess: () -> Unit) -> Unit,
  onOpenOtherProfile: () -> Unit,
  onRequestBlockUser: () -> Unit,
  onUnblockUser: () -> Unit,
  onRequestReportUser: () -> Unit,
  onRequestReportMessage: (DirectMessage) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }

  var messageText by remember { mutableStateOf("") }
  val listState = rememberLazyListState()
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val otherUserName = chat.otherParticipantName(currentUserId).ifBlank { "Usuario" }
  val otherPhotoUrl = chat.otherParticipantPhotoUrl(currentUserId)

  LaunchedEffect(messagesState) {
    val count = (messagesState as? UiState.Success)?.data?.size ?: 0
    if (count > 0) {
      listState.animateScrollToItem(count - 1)
    }
  }

  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier = Modifier
      .fillMaxSize()
      .imePadding()
      .testTag("direct_chat_thread_screen"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
    ) {
      // Top chat header with avatar, text-only indicator, Block & Report actions
      Surface(
        color = MaterialTheme.colorScheme.surface,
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
            modifier = Modifier.testTag("close_direct_chat_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Volver a mensajes",
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(14.dp))
              .clickable { onOpenOtherProfile() }
              .padding(horizontal = 4.dp, vertical = 4.dp),
          ) {
            UserAvatarImage(
              displayName = otherUserName,
              photoUrl = otherPhotoUrl,
              size = 42.dp,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = otherUserName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Rounded.Lock,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(12.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "Chat privado • Solo texto",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }

          IconButton(
            onClick = if (isBlockedByMe) onUnblockUser else onRequestBlockUser,
            enabled = !isUpdatingSafety,
            modifier = Modifier.testTag("chat_block_user_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Block,
              contentDescription = if (isBlockedByMe) "Desbloquear usuario" else "Bloquear usuario",
              tint = if (isBlockedByMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
          }

          IconButton(
            onClick = onRequestReportUser,
            enabled = !isUpdatingSafety,
            modifier = Modifier.testTag("chat_report_user_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Flag,
              contentDescription = "Denunciar usuario",
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }

      // Text-only safety notice
      Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("direct_chat_text_only_notice"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(13.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Chat solo de texto: no se permite enviar imágenes ni videos.",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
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
                UserAvatarImage(
                  displayName = otherUserName,
                  photoUrl = otherPhotoUrl,
                  size = 70.dp,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                  text = "Conversación privada con $otherUserName",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface,
                  textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = "Pueden coordinar entregas o compartir información de contacto de forma segura. Sólo se admiten mensajes de texto.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                  .testTag("direct_chat_messages_list"),
              ) {
                items(messagesState.data, key = { it.id }) { msg ->
                  val isMine = msg.senderId == currentUserId
                  DirectChatMessageBubble(
                    message = msg,
                    isMine = isMine,
                    onReportMessage = { onRequestReportMessage(msg) },
                  )
                }
              }
            }
          }
        }
      }

      // Bottom composer: strictly text-only (no image/video attachments), or unblock prompt if blocked
      if (isBlockedByMe) {
        Surface(
          color = MaterialTheme.colorScheme.errorContainer,
          shadowElevation = 6.dp,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("direct_chat_blocked_banner"),
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 14.dp),
          ) {
            Text(
              text = "Bloqueaste a $otherUserName. No podrás enviar ni recibir mensajes en este chat.",
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
              color = MaterialTheme.colorScheme.onErrorContainer,
              textAlign = TextAlign.Center,
            )
            OutlinedButton(
              onClick = onUnblockUser,
              enabled = !isUpdatingSafety,
              shape = RoundedCornerShape(50),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.5f)),
              modifier = Modifier.testTag("chat_unblock_user_button"),
            ) {
              Text("Desbloquear a $otherUserName", color = MaterialTheme.colorScheme.onErrorContainer)
            }
          }
        }
      } else {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shadowElevation = 8.dp,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("direct_chat_text_only_composer"),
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
              placeholder = { Text("Escribe un mensaje de texto...", color = MaterialTheme.colorScheme.onSurfaceVariant) },
              maxLines = 4,
              shape = RoundedCornerShape(24.dp),
              colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.background,
                unfocusedContainerColor = MaterialTheme.colorScheme.background,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                cursorColor = MaterialTheme.colorScheme.primary,
              ),
              modifier = Modifier
                .weight(1f)
                .testTag("direct_chat_message_input"),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
              color = if (messageText.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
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
                modifier = Modifier.testTag("send_direct_message_button"),
              ) {
                if (isSending) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                  )
                } else {
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Enviar mensaje de texto",
                    tint = if (messageText.isNotBlank()) {
                      MaterialTheme.colorScheme.onPrimary
                    } else {
                      MaterialTheme.colorScheme.onPrimaryContainer
                    },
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
private fun DirectChatMessageBubble(
  message: DirectMessage,
  isMine: Boolean,
  onReportMessage: () -> Unit,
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
        color = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(
          topStart = 20.dp,
          topEnd = 20.dp,
          bottomStart = if (isMine) 20.dp else 6.dp,
          bottomEnd = if (isMine) 6.dp else 20.dp,
        ),
        border = if (isMine) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.widthIn(max = 290.dp),
      ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
          Text(
            text = message.text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
          )
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = formatRelativeTime(message.createdAt),
            style = MaterialTheme.typography.labelSmall,
            color = if (isMine) {
              MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
          )
        }
      }

      if (!isMine) {
        IconButton(
          onClick = onReportMessage,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("report_direct_message_${message.id}"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Flag,
            contentDescription = "Denunciar este mensaje",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}
