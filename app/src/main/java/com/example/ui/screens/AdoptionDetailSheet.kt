package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AdoptionComment
import com.example.data.model.AdoptionPost
import com.example.data.model.ReportReason
import com.example.ui.components.ReportPostDialog
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.DarkLavenderContainer
import com.example.ui.theme.DarkLavenderInk
import com.example.ui.theme.DarkSkyContainer
import com.example.ui.theme.DarkSkyInk
import com.example.ui.theme.LavenderDeepInk
import com.example.ui.theme.LavenderPastel
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.SkyDeepInk
import com.example.ui.theme.SkyPastel
import com.example.ui.viewmodel.UiState
import com.example.ui.components.ExpirationWarningBanner
import com.example.ui.components.PurgedMediaNotice
import com.example.util.ExpirationState
import com.example.util.GeoPointData
import com.example.util.LocationHelper
import com.example.util.MediaHelper
import com.example.util.PostExpirationPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdoptionDetailSheet(
  adoption: AdoptionPost,
  currentUserId: String,
  userLocation: GeoPointData?,
  commentsState: UiState<List<AdoptionComment>>,
  isSubmittingComment: Boolean,
  isOpeningChat: Boolean,
  alreadyReported: Boolean = false,
  onSendComment: (String, onSuccess: () -> Unit) -> Unit,
  onStartPrivateChat: (AdoptionPost) -> Unit,
  onMarkAsAdopted: (String) -> Unit,
  onExtendExpiry: (AdoptionPost) -> Unit = {},
  onEditAdoption: (AdoptionPost) -> Unit = {},
  onDeleteAdoption: (String) -> Unit,
  onReportAdoption: (ReportReason, String?) -> Unit,
  onUserClick: (userId: String, userName: String) -> Unit = { _, _ -> },
  onDismiss: () -> Unit,
) {
  BackHandler { onDismiss() }

  var commentText by remember { mutableStateOf("") }
  var showDeleteConfirm by remember { mutableStateOf(false) }
  var showReportDialog by remember { mutableStateOf(false) }
  var showZoomDialog by remember { mutableStateOf(false) }
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current

  val isOwner = adoption.authorId == currentUserId
  val distanceLabel = remember(userLocation, adoption.latitude, adoption.longitude) {
    userLocation?.let {
      LocationHelper.formatDistance(
        LocationHelper.distanceKm(it.latitude, it.longitude, adoption.latitude, adoption.longitude)
      )
    }
  }

  val heroBitmap by produceState<Bitmap?>(initialValue = null, adoption.photoBase64) {
    value = withContext(Dispatchers.Default) {
      MediaHelper.decodeBase64Bitmap(adoption.photoBase64)
    }
  }

  val isDark = LocalIsDarkTheme.current
  val lavenderContainer = if (isDark) DarkLavenderContainer else LavenderPastel
  val lavenderInk = if (isDark) DarkLavenderInk else LavenderDeepInk
  val skyContainer = if (isDark) DarkSkyContainer else SkyPastel
  val skyInk = if (isDark) DarkSkyInk else SkyDeepInk

  Surface(
    color = MaterialTheme.colorScheme.background,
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
      // Header bar
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 10.dp, vertical = 8.dp),
      ) {
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("close_adoption_detail_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Volver a adopciones",
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = adoption.petName,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
          )
          Text(
            text = if (adoption.adopted) "Ya encontró hogar" else "Disponible para adopción",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (isOwner && !adoption.isUnderReview) {
          IconButton(
            onClick = { onEditAdoption(adoption) },
            modifier = Modifier.testTag("edit_adoption_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Edit,
              contentDescription = "Editar publicación",
              tint = MaterialTheme.colorScheme.secondary,
            )
          }
        }
        if (!isOwner) {
          IconButton(
            onClick = { showReportDialog = true },
            enabled = !alreadyReported,
            modifier = Modifier.testTag("report_adoption_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Flag,
              contentDescription = if (alreadyReported) "Ya denunciaste esta publicación" else "Denunciar publicación",
              tint = if (alreadyReported) {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
              } else {
                MaterialTheme.colorScheme.error
              },
            )
          }
        }
      }

      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .testTag("adoption_detail_list"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        item {
          Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (adoption.isMediaPurged && adoption.photoBase64.isBlank()) {
              PurgedMediaNotice()
            } else {
              // Instagram-like photo hero
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .aspectRatio(1.05f)
                  .clip(RoundedCornerShape(24.dp))
                  .clickable(enabled = heroBitmap != null && !adoption.shouldBlurMedia) {
                    showZoomDialog = true
                  },
              ) {
                AdoptionPhotoImage(
                  photoBase64 = adoption.photoBase64,
                  contentDescription = "Foto de ${adoption.petName}",
                  blurred = adoption.shouldBlurMedia,
                  reportCount = adoption.reportCount,
                  compactBlurOverlay = false,
                  modifier = Modifier.fillMaxSize(),
                )

              Surface(
                color = if (adoption.adopted) lavenderContainer else MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                  .align(Alignment.TopStart)
                  .padding(12.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                  Icon(
                    imageVector = if (adoption.adopted) Icons.Rounded.CheckCircle else Icons.Rounded.VolunteerActivism,
                    contentDescription = null,
                    tint = if (adoption.adopted) lavenderInk else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = if (adoption.adopted) "Adoptado" else "En adopción",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (adoption.adopted) lavenderInk else MaterialTheme.colorScheme.onSecondaryContainer,
                  )
                }
              }

              if (distanceLabel != null) {
                Surface(
                  color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                  shape = RoundedCornerShape(50),
                  modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
                ) {
                  Text(
                    text = distanceLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                  )
                }
              }
            }
          }

            // Traits badges
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              TraitPill(adoption.animalKind.labelEs, skyContainer, skyInk, Icons.Rounded.Pets)
              TraitPill(adoption.petSex.labelEs, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
              TraitPill(adoption.petAgeGroup.labelEs, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
              TraitPill("Tamaño ${adoption.petSize.labelEs.lowercase()}", lavenderContainer, lavenderInk)
              if (!adoption.breed.isNullOrBlank()) {
                TraitPill(adoption.breed, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurface)
              }
              if (adoption.vaccinated) {
                TraitPill("Vacunado", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Icons.Rounded.MedicalServices)
              }
              if (adoption.sterilized) {
                TraitPill("Esterilizado", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Icons.Rounded.CheckCircle)
              }
            }

            // Publisher & location meta card
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant,
              shape = RoundedCornerShape(18.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                      .weight(1f, fill = false)
                      .minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(10.dp))
                      .clickable { onUserClick(adoption.authorId, adoption.authorName) }
                      .padding(horizontal = 4.dp, vertical = 4.dp)
                      .testTag("adoption_author_name_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Person,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                      text = "Publica ${adoption.authorName}",
                      style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        textDecoration = TextDecoration.Underline,
                      ),
                      color = MaterialTheme.colorScheme.primary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = formatRelativeTime(adoption.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = adoption.locationLabel.ifBlank { "Ubicación registrada en el mapa" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            Text(
              text = adoption.description,
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onBackground,
            )

            // Private DM CTA or Owner Management Controls
            if (isOwner) {
              val expirationState = remember(adoption.status, adoption.expiresAt, adoption.updatedAt, adoption.createdAt) {
                PostExpirationPolicy.evaluateAdoption(adoption)
              }
              Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                if (expirationState is ExpirationState.ExpiringSoon) {
                  ExpirationWarningBanner(
                    daysRemaining = expirationState.daysRemaining,
                    isAdoption = true,
                    onExtend = { onExtendExpiry(adoption) },
                  )
                }
                if (!adoption.isUnderReview) {
                  OutlinedButton(
                    onClick = { onEditAdoption(adoption) },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                    modifier = Modifier
                      .fillMaxWidth()
                      .testTag("edit_adoption_cta_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Edit,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.secondary,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Editar publicación", color = MaterialTheme.colorScheme.secondary)
                  }
                }
                Row(
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  if (!adoption.adopted) {
                    Button(
                      onClick = { onMarkAsAdopted(adoption.id) },
                      shape = RoundedCornerShape(50),
                      colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                      ),
                      modifier = Modifier
                        .weight(1f)
                        .testTag("mark_adopted_button"),
                    ) {
                      Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Marcar adoptado", maxLines = 1)
                    }
                  }
                  OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier
                      .let { if (adoption.adopted) it.fillMaxWidth() else it }
                      .testTag("delete_adoption_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.DeleteOutline,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                  }
                }
              }
            } else {
              Button(
                onClick = { onStartPrivateChat(adoption) },
                enabled = !isOpeningChat,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(52.dp)
                  .testTag("start_adoption_dm_button"),
              ) {
                if (isOpeningChat) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("Abriendo chat privado...")
                } else {
                  Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = "Enviar mensaje privado a ${adoption.authorName}",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                  )
                }
              }
              TextButton(
                onClick = { showReportDialog = true },
                enabled = !alreadyReported,
                modifier = Modifier.align(Alignment.End),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Flag,
                  contentDescription = null,
                  tint = if (alreadyReported) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = if (alreadyReported) "Ya denunciaste esta publicación" else "Denunciar esta publicación",
                  color = if (alreadyReported) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                  style = MaterialTheme.typography.labelMedium,
                )
              }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Rounded.ChatBubbleOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Preguntas y comentarios (${adoption.commentCount})",
                style = MaterialTheme.typography.titleMedium,
              )
            }
          }
        }

        when (commentsState) {
          is UiState.Loading -> {
            item {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(20.dp),
              ) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp))
              }
            }
          }
          is UiState.Error -> {
            item {
              Text(
                text = commentsState.message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 20.dp),
              )
            }
          }
          is UiState.Success -> {
            if (commentsState.data.isEmpty()) {
              item {
                Surface(
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  shape = RoundedCornerShape(16.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                ) {
                  Text(
                    text = "Aún no hay preguntas públicas. Escribe aquí para consultar o envía un mensaje privado directo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                  )
                }
              }
            } else {
              items(commentsState.data, key = { it.id }) { comment ->
                AdoptionCommentCard(
                  comment = comment,
                  onAuthorClick = { onUserClick(comment.authorId, comment.authorName) },
                  modifier = Modifier.padding(horizontal = 20.dp),
                )
              }
            }
          }
        }

        item { Spacer(modifier = Modifier.height(10.dp)) }
      }

      // Sticky comment composer
      Surface(
        color = MaterialTheme.colorScheme.surface,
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
            value = commentText,
            onValueChange = { if (it.length <= 500) commentText = it },
            placeholder = { Text("Haz una pregunta o comentario...", color = MaterialTheme.colorScheme.onSurfaceVariant) },
            maxLines = 3,
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedContainerColor = MaterialTheme.colorScheme.background,
              unfocusedContainerColor = MaterialTheme.colorScheme.background,
              focusedTextColor = MaterialTheme.colorScheme.onBackground,
              unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
            ),
            modifier = Modifier
              .weight(1f)
              .testTag("adoption_comment_input"),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Surface(
            color = if (commentText.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(48.dp),
          ) {
            IconButton(
              onClick = {
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
                onSendComment(commentText) { commentText = "" }
              },
              enabled = commentText.isNotBlank() && !isSubmittingComment,
              modifier = Modifier.testTag("send_adoption_comment_button"),
            ) {
              if (isSubmittingComment) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  color = MaterialTheme.colorScheme.onPrimary,
                  strokeWidth = 2.dp,
                )
              } else {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.Send,
                  contentDescription = "Enviar comentario",
                  tint = if (commentText.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
          }
        }
      }
    }
  }

  if (showZoomDialog && !adoption.shouldBlurMedia && heroBitmap != null) {
    Dialog(
      onDismissRequest = { showZoomDialog = false },
      properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.92f))
          .clickable { showZoomDialog = false },
      ) {
        Image(
          bitmap = heroBitmap!!.asImageBitmap(),
          contentDescription = adoption.petName,
          contentScale = ContentScale.Fit,
          modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        )
        IconButton(
          onClick = { showZoomDialog = false },
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(24.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Cerrar foto",
            tint = Color.White,
          )
        }
      }
    }
  }

  if (showDeleteConfirm) {
    AlertDialog(
      onDismissRequest = { showDeleteConfirm = false },
      title = { Text("Eliminar publicación") },
      text = { Text("¿Seguro que deseas retirar a ${adoption.petName} de la galería de adopción?") },
      confirmButton = {
        Button(
          onClick = {
            showDeleteConfirm = false
            onDeleteAdoption(adoption.id)
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text("Eliminar")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteConfirm = false }) {
          Text("Cancelar")
        }
      },
    )
  }

  if (showReportDialog) {
    ReportPostDialog(
      titleText = "Denunciar publicación de adopción",
      onDismiss = { showReportDialog = false },
      onSubmit = { reason, details ->
        showReportDialog = false
        onReportAdoption(reason, details)
      },
    )
  }
}

@Composable
private fun TraitPill(
  text: String,
  containerColor: Color,
  contentColor: Color,
  icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
  Surface(
    color = containerColor,
    shape = RoundedCornerShape(50),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = contentColor,
          modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(5.dp))
      }
      Text(
        text = text,
        color = contentColor,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
      )
    }
  }
}

@Composable
private fun AdoptionCommentCard(
  comment: AdoptionComment,
  onAuthorClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(34.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
          .clickable { onAuthorClick() },
      ) {
        Text(
          text = comment.authorName.take(1).uppercase(),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = comment.authorName,
            style = MaterialTheme.typography.labelLarge.copy(
              fontWeight = FontWeight.Bold,
              textDecoration = TextDecoration.Underline,
            ),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
              .weight(1f, fill = false)
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(8.dp))
              .clickable { onAuthorClick() }
              .padding(horizontal = 2.dp, vertical = 2.dp)
              .testTag("adoption_comment_author_${comment.id}"),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = formatRelativeTime(comment.createdAt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = comment.text,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
      }
    }
  }
}
