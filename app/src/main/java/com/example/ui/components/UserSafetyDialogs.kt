package com.example.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.model.BlockedUser
import com.example.data.model.UserQuickProfileTarget
import com.example.data.model.UserReportReason

@Composable
fun UserAvatarImage(
  displayName: String,
  photoUrl: String?,
  size: Dp = 44.dp,
  containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
  contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = containerColor,
    shape = CircleShape,
    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surface),
    modifier = modifier.size(size),
  ) {
    Box(contentAlignment = Alignment.Center) {
      if (!photoUrl.isNullOrBlank()) {
        AsyncImage(
          model = photoUrl,
          contentDescription = "Foto de $displayName",
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape),
        )
      } else {
        val initial = displayName.trim().take(1).uppercase()
        if (initial.isNotEmpty()) {
          Text(
            text = initial,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = contentColor,
          )
        } else {
          Icon(
            imageVector = Icons.Rounded.Person,
            contentDescription = "Foto de $displayName",
            tint = contentColor,
            modifier = Modifier.size(size * 0.52f),
          )
        }
      }
    }
  }
}

@Composable
fun UserQuickProfileDialog(
  target: UserQuickProfileTarget,
  isSelf: Boolean,
  isBlocked: Boolean,
  isOpeningChat: Boolean,
  isUpdatingSafety: Boolean,
  onDismiss: () -> Unit,
  onSendPrivateMessage: () -> Unit,
  onBlockUser: () -> Unit,
  onUnblockUser: () -> Unit,
  onReportUser: () -> Unit,
) {
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(28.dp),
      shadowElevation = 12.dp,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("user_quick_profile_dialog"),
    ) {
      Box(modifier = Modifier.fillMaxWidth()) {
        IconButton(
          onClick = onDismiss,
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(6.dp)
            .testTag("close_quick_profile_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Cerrar ventana de usuario",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 24.dp),
        ) {
          Spacer(modifier = Modifier.height(4.dp))

          UserAvatarImage(
            displayName = target.displayName,
            photoUrl = target.photoUrl,
            size = 86.dp,
            modifier = Modifier.testTag("quick_profile_avatar"),
          )

          Text(
            text = target.displayName,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("quick_profile_name"),
          )

          if (isBlocked) {
            Surface(
              color = MaterialTheme.colorScheme.errorContainer,
              shape = RoundedCornerShape(50),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Block,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Usuario bloqueado",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
            }
          } else {
            Surface(
              color = MaterialTheme.colorScheme.secondaryContainer,
              shape = RoundedCornerShape(50),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Lock,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                  text = if (isSelf) "Tu perfil público" else "Chat privado solo de texto",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
              }
            }
          }

          if (isSelf) {
            Text(
              text = "Así te ven otros usuarios cuando tocan tu nombre en publicaciones o comentarios.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
            Button(
              onClick = onDismiss,
              shape = RoundedCornerShape(50),
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            ) {
              Text("Cerrar")
            }
          } else if (isBlocked) {
            Text(
              text = "Bloqueaste a esta persona. No podrán enviarse mensajes privados hasta que la desbloquees.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
            Button(
              onClick = onUnblockUser,
              enabled = !isUpdatingSafety,
              shape = RoundedCornerShape(50),
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("quick_profile_unblock_button"),
            ) {
              Text("Desbloquear usuario")
            }
            TextButton(
              onClick = onReportUser,
              enabled = !isUpdatingSafety,
              modifier = Modifier.testTag("quick_profile_report_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Flag,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("Denunciar usuario", color = MaterialTheme.colorScheme.error)
            }
          } else {
            Button(
              onClick = onSendPrivateMessage,
              enabled = !isOpeningChat && !isUpdatingSafety,
              shape = RoundedCornerShape(50),
              contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("quick_profile_send_dm_button"),
            ) {
              if (isOpeningChat) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  color = MaterialTheme.colorScheme.onPrimary,
                  strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Abriendo chat...")
              } else {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.Send,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Enviar mensaje privado",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
              }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

            Row(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              OutlinedButton(
                onClick = onBlockUser,
                enabled = !isUpdatingSafety,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("quick_profile_block_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Block,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Bloquear", color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
              }
              OutlinedButton(
                onClick = onReportUser,
                enabled = !isUpdatingSafety,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("quick_profile_report_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Flag,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Denunciar", color = MaterialTheme.colorScheme.error, maxLines = 1)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun BlockUserConfirmDialog(
  targetName: String,
  isBusy: Boolean,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    titleContentColor = MaterialTheme.colorScheme.onSurface,
    textContentColor = MaterialTheme.colorScheme.onSurface,
    title = {
      Text(
        text = "Bloquear a $targetName",
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
      )
    },
    text = {
      Text(
        text = "Si bloqueas a $targetName, ninguno de los dos podrá enviarse mensajes privados. Podrás desbloquearlo en cualquier momento desde tu lista de usuarios bloqueados.",
        style = MaterialTheme.typography.bodyMedium,
      )
    },
    confirmButton = {
      Button(
        onClick = onConfirm,
        enabled = !isBusy,
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.error,
          contentColor = MaterialTheme.colorScheme.onError,
        ),
        modifier = Modifier.testTag("confirm_block_user_button"),
      ) {
        Text("Bloquear")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isBusy) {
        Text("Cancelar")
      }
    },
  )
}

@Composable
fun ReportChatUserDialog(
  targetUserName: String,
  messageExcerpt: String? = null,
  alreadyBlocked: Boolean = false,
  isBusy: Boolean = false,
  onDismiss: () -> Unit,
  onSubmit: (reason: UserReportReason, details: String?, alsoBlock: Boolean) -> Unit,
) {
  var selectedReason by remember { mutableStateOf(UserReportReason.OFFENSIVE_MESSAGES) }
  var details by remember { mutableStateOf("") }
  var alsoBlock by remember(alreadyBlocked) { mutableStateOf(!alreadyBlocked) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    titleContentColor = MaterialTheme.colorScheme.onSurface,
    textContentColor = MaterialTheme.colorScheme.onSurface,
    title = {
      Text(
        text = if (messageExcerpt != null) "Denunciar mensaje" else "Denunciar a $targetUserName",
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
      )
    },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.verticalScroll(rememberScrollState()),
      ) {
        if (!messageExcerpt.isNullOrBlank()) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(10.dp)) {
              Text(
                text = "Mensaje reportado de $targetUserName:",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = "\"$messageExcerpt\"",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        Text(
          text = "Selecciona el motivo de la denuncia:",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        UserReportReason.entries.forEach { reason ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .clickable { selectedReason = reason }
              .padding(vertical = 2.dp)
              .testTag("user_report_reason_${reason.key}"),
          ) {
            RadioButton(
              selected = selectedReason == reason,
              onClick = { selectedReason = reason },
            )
            Text(
              text = reason.labelEs,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }

        OutlinedTextField(
          value = details,
          onValueChange = { if (it.length <= 400) details = it },
          label = { Text("Detalles adicionales (opcional)") },
          minLines = 2,
          maxLines = 4,
          shape = RoundedCornerShape(14.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.background,
            unfocusedContainerColor = MaterialTheme.colorScheme.background,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            focusedLabelColor = MaterialTheme.colorScheme.primary,
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .testTag("user_report_details_input"),
        )

        if (!alreadyBlocked) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .clickable { alsoBlock = !alsoBlock }
              .padding(vertical = 2.dp)
              .testTag("user_report_also_block_row"),
          ) {
            Checkbox(
              checked = alsoBlock,
              onCheckedChange = { alsoBlock = it },
            )
            Text(
              text = "Bloquear también a $targetUserName",
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onSubmit(selectedReason, details.takeIf { it.isNotBlank() }, alsoBlock) },
        enabled = !isBusy,
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.error,
          contentColor = MaterialTheme.colorScheme.onError,
        ),
        modifier = Modifier.testTag("confirm_report_user_button"),
      ) {
        Text("Enviar denuncia")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isBusy) {
        Text("Cancelar")
      }
    },
  )
}

@Composable
fun BlockedUsersManagementDialog(
  blockedUsers: List<BlockedUser>,
  isBusy: Boolean,
  onUnblock: (BlockedUser) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    titleContentColor = MaterialTheme.colorScheme.onSurface,
    textContentColor = MaterialTheme.colorScheme.onSurface,
    title = {
      Text(
        text = "Usuarios bloqueados (${blockedUsers.size})",
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
      )
    },
    text = {
      if (blockedUsers.isEmpty()) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(34.dp),
          )
          Text(
            text = "No tienes usuarios bloqueados.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 320.dp),
        ) {
          items(blockedUsers, key = { it.blockedUserId }) { blocked ->
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant,
              shape = RoundedCornerShape(16.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              ) {
                UserAvatarImage(
                  displayName = blocked.blockedUserName,
                  photoUrl = null,
                  size = 36.dp,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = blocked.blockedUserName.ifBlank { "Usuario" },
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                TextButton(
                  onClick = { onUnblock(blocked) },
                  enabled = !isBusy,
                  modifier = Modifier.testTag("unblock_user_item_${blocked.blockedUserId}"),
                ) {
                  Text("Desbloquear")
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Cerrar")
      }
    },
  )
}
