package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PetPost
import com.example.data.model.PostComment
import com.example.data.model.ReportReason
import com.example.ui.components.AnimalTypePill
import com.example.ui.components.CategoryPill
import com.example.ui.components.PostMediaViewer
import com.example.ui.components.ReportPostDialog
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.DarkLavenderContainer
import com.example.ui.theme.DarkLavenderInk
import com.example.ui.theme.LavenderDeepInk
import com.example.ui.theme.LavenderPastel
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.viewmodel.SimilarityUiState
import com.example.ui.viewmodel.UiState
import com.example.util.GeoPointData
import com.example.ui.components.ExpirationWarningBanner
import com.example.ui.components.PurgedMediaNotice
import com.example.ui.components.SimilarPetsRecommendationSection
import com.example.util.ExpirationState
import com.example.util.LocationHelper
import com.example.util.PostExpirationPolicy

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostDetailSheet(
  post: PetPost,
  currentUserId: String,
  userLocation: GeoPointData?,
  commentsState: UiState<List<PostComment>>,
  isSubmittingComment: Boolean,
  alreadyReported: Boolean = false,
  onSendComment: (String, onSuccess: () -> Unit) -> Unit,
  onMarkResolved: (String) -> Unit,
  onExtendExpiry: (PetPost) -> Unit = {},
  onEditPost: (PetPost) -> Unit = {},
  onDeletePost: (String) -> Unit,
  onReportPost: (ReportReason, String?) -> Unit,
  onCenterOnMap: (PetPost) -> Unit,
  onUserClick: (userId: String, userName: String) -> Unit = { _, _ -> },
  similarState: SimilarityUiState = SimilarityUiState.Idle,
  onRefreshSimilar: (PetPost) -> Unit = {},
  onOpenSimilarPost: (PetPost) -> Unit = {},
  onDismiss: () -> Unit,
) {
  BackHandler { onDismiss() }

  var commentText by remember { mutableStateOf("") }
  var showReportDialog by remember { mutableStateOf(false) }
  var showDeleteConfirm by remember { mutableStateOf(false) }
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current

  val isAuthor = post.authorId == currentUserId
  val distanceLabel = remember(userLocation, post.latitude, post.longitude) {
    userLocation?.let {
      LocationHelper.formatDistance(
        LocationHelper.distanceKm(it.latitude, it.longitude, post.latitude, post.longitude)
      )
    }
  }

  val isDark = LocalIsDarkTheme.current
  val lavenderContainer = if (isDark) DarkLavenderContainer else LavenderPastel
  val lavenderInk = if (isDark) DarkLavenderInk else LavenderDeepInk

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
          modifier = Modifier.testTag("close_detail_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Volver",
          )
        }
        Text(
          text = "Detalle del reporte",
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.weight(1f),
        )
        IconButton(
          onClick = { onCenterOnMap(post) },
          modifier = Modifier.testTag("center_on_map_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.MyLocation,
            contentDescription = "Ver ubicación en el mapa",
            tint = MaterialTheme.colorScheme.secondary,
          )
        }
        if (isAuthor && !post.isUnderReview) {
          IconButton(
            onClick = { onEditPost(post) },
            modifier = Modifier.testTag("edit_post_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Edit,
              contentDescription = "Editar publicación",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
        if (!isAuthor) {
          IconButton(
            onClick = { showReportDialog = true },
            enabled = !alreadyReported,
            modifier = Modifier.testTag("report_post_button"),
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
          .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        item {
          Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              CategoryPill(category = post.postCategory, isResolved = post.isResolved)
              AnimalTypePill(animalType = post.animalKind)
              if (distanceLabel != null) {
                Surface(
                  color = lavenderContainer,
                  shape = RoundedCornerShape(50),
                ) {
                  Text(
                    text = distanceLabel,
                    color = lavenderInk,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                  )
                }
              }
            }

            Text(
              text = post.title,
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )

            // Author & location meta card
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
                      .clickable { onUserClick(post.authorId, post.authorName) }
                      .padding(horizontal = 4.dp, vertical = 4.dp)
                      .testTag("post_author_name_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Person,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                      text = "Publicado por ${post.authorName}",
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
                    text = formatRelativeTime(post.createdAt),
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
                    text = buildString {
                      append(post.locationLabel.ifBlank { "Ubicación marcada en el mapa" })
                      append(if (post.manualLocation) " • Pin manual" else " • GPS")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            if (post.isMediaPurged) {
              PurgedMediaNotice()
            } else {
              PostMediaViewer(post = post)
            }

            Text(
              text = post.description,
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onBackground,
            )

            // Author controls or Report CTA
            if (isAuthor) {
              val expirationState = remember(post.status, post.expiresAt, post.updatedAt, post.createdAt) {
                PostExpirationPolicy.evaluatePost(post)
              }
              Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                if (expirationState is ExpirationState.ExpiringSoon) {
                  ExpirationWarningBanner(
                    daysRemaining = expirationState.daysRemaining,
                    isAdoption = false,
                    onExtend = { onExtendExpiry(post) },
                  )
                }
                if (!post.isUnderReview) {
                  OutlinedButton(
                    onClick = { onEditPost(post) },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    modifier = Modifier
                      .fillMaxWidth()
                      .testTag("edit_post_cta_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Edit,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Editar publicación", color = MaterialTheme.colorScheme.primary)
                  }
                }
                Row(
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  if (!post.isResolved) {
                    Button(
                      onClick = { onMarkResolved(post.id) },
                      shape = RoundedCornerShape(50),
                      colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                      ),
                      modifier = Modifier
                        .weight(1f)
                        .testTag("mark_resolved_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Marcar resuelto", maxLines = 1)
                    }
                  }
                  OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier
                      .let { if (post.isResolved) it.fillMaxWidth() else it }
                      .testTag("delete_post_button"),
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

            SimilarPetsRecommendationSection(
              state = similarState,
              sourceCategory = post.postCategory,
              isDraftMode = false,
              onSelectMatch = onOpenSimilarPost,
              onRetry = { onRefreshSimilar(post) },
            )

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
                text = "Comentarios y preguntas (${post.commentCount})",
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
                  .padding(24.dp),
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
                    text = "Aún no hay comentarios. ¡Escribe si viste a la mascota o tienes información útil!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                  )
                }
              }
            } else {
              items(commentsState.data, key = { it.id }) { comment ->
                CommentItemCard(
                  comment = comment,
                  onAuthorClick = { onUserClick(comment.authorId, comment.authorName) },
                  modifier = Modifier.padding(horizontal = 20.dp),
                )
              }
            }
          }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
      }

      // Sticky comment input bar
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
            placeholder = { Text("Escribe un comentario o pregunta...", color = MaterialTheme.colorScheme.onSurfaceVariant) },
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
              .testTag("comment_input"),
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
                onSendComment(commentText) {
                  commentText = ""
                }
              },
              enabled = commentText.isNotBlank() && !isSubmittingComment,
              modifier = Modifier.testTag("send_comment_button"),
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

  if (showReportDialog) {
    ReportPostDialog(
      onDismiss = { showReportDialog = false },
      onSubmit = { reason, details ->
        showReportDialog = false
        onReportPost(reason, details)
      },
    )
  }

  if (showDeleteConfirm) {
    AlertDialog(
      onDismissRequest = { showDeleteConfirm = false },
      title = { Text("Eliminar publicación") },
      text = { Text("¿Seguro que deseas eliminar esta publicación del mapa? Esta acción no se puede deshacer.") },
      confirmButton = {
        Button(
          onClick = {
            showDeleteConfirm = false
            onDeletePost(post.id)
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
}

@Composable
private fun CommentItemCard(
  comment: PostComment,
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
          .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
          .clickable { onAuthorClick() },
      ) {
        Text(
          text = comment.authorName.take(1).uppercase(),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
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
              .testTag("comment_author_${comment.id}"),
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
