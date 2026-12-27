package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.ImageModerationService
import com.example.ai.ScannedPostDraft
import com.example.data.model.AnimalType
import com.example.data.model.PetPost
import com.example.data.model.PostCategory
import com.example.ui.components.InteractivePinPickerMap
import com.example.ui.components.SimilarPetsRecommendationSection
import com.example.ui.components.categoryStyle
import com.example.ui.viewmodel.SimilarityUiState
import com.example.util.GeoPointData
import com.example.util.LocationHelper
import com.example.util.MediaHelper
import com.example.util.PreparedMedia
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PublishPostSheet(
  initialLocation: GeoPointData,
  isGpsAcquired: Boolean,
  isPublishing: Boolean,
  editingPost: PetPost? = null,
  initialDraft: ScannedPostDraft? = null,
  onRequestRefreshGps: (onResult: (GeoPointData) -> Unit) -> Unit,
  onPublish: (
    category: PostCategory,
    animalType: AnimalType,
    title: String,
    description: String,
    latitude: Double,
    longitude: Double,
    locationLabel: String,
    isManualLocation: Boolean,
    media: PreparedMedia?,
  ) -> Unit,
  onSaveEdit: ((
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
  ) -> Unit)? = null,
  similarState: SimilarityUiState = SimilarityUiState.Idle,
  onSearchSimilar: (
    bitmap: Bitmap?,
    category: PostCategory,
    animalType: AnimalType,
    latitude: Double,
    longitude: Double,
    titleHint: String,
    descriptionHint: String,
    excludePostId: String?,
  ) -> Unit = { _, _, _, _, _, _, _, _ -> },
  onOpenSimilarPost: (PetPost) -> Unit = {},
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val isEditMode = editingPost != null

  var showManualMapPicker by remember { mutableStateOf(false) }

  BackHandler {
    if (showManualMapPicker) {
      showManualMapPicker = false
    } else if (!isPublishing) {
      onDismiss()
    }
  }

  var category by remember(editingPost?.id, initialDraft) {
    mutableStateOf(editingPost?.postCategory ?: initialDraft?.category ?: PostCategory.LOST)
  }
  var animalType by remember(editingPost?.id, initialDraft) {
    mutableStateOf(editingPost?.animalKind ?: initialDraft?.animalType ?: AnimalType.DOG)
  }
  var status by remember(editingPost?.id) {
    mutableStateOf(editingPost?.status?.takeIf { it in listOf("active", "resolved") } ?: "active")
  }
  var title by remember(editingPost?.id, initialDraft) {
    mutableStateOf(editingPost?.title ?: initialDraft?.title.orEmpty())
  }
  var description by remember(editingPost?.id, initialDraft) {
    mutableStateOf(editingPost?.description ?: initialDraft?.description.orEmpty())
  }

  var pinLat by remember(editingPost?.id, initialDraft) {
    mutableDoubleStateOf(editingPost?.latitude ?: initialDraft?.locationGeo?.latitude ?: initialLocation.latitude)
  }
  var pinLng by remember(editingPost?.id, initialDraft) {
    mutableDoubleStateOf(editingPost?.longitude ?: initialDraft?.locationGeo?.longitude ?: initialLocation.longitude)
  }
  var locationLabel by remember(editingPost?.id, initialDraft) {
    mutableStateOf(editingPost?.locationLabel ?: initialDraft?.locationGeo?.label ?: initialLocation.label)
  }
  var isManualLocation by remember(editingPost?.id, initialDraft) {
    mutableStateOf(editingPost?.manualLocation ?: initialDraft?.isManualLocation ?: !isGpsAcquired)
  }
  var hasEditedLocation by remember(editingPost?.id, initialDraft) {
    mutableStateOf(editingPost == null && initialDraft?.locationGeo == null)
  }
  var recenterNonce by remember { mutableIntStateOf(0) }

  var media by remember(editingPost?.id, initialDraft) {
    mutableStateOf<PreparedMedia?>(if (editingPost == null) initialDraft?.media else null)
  }
  var keepExistingMedia by remember(editingPost?.id, initialDraft) {
    mutableStateOf(
      editingPost != null &&
        editingPost.mediaType != "none" &&
        (!editingPost.mediaBase64.isNullOrBlank() || !editingPost.thumbnailBase64.isNullOrBlank())
    )
  }
  var isProcessingMedia by remember { mutableStateOf(false) }
  var isModeratingMedia by remember { mutableStateOf(false) }
  var isRotatingMedia by remember(editingPost?.id) { mutableStateOf(false) }
  var mediaNote by remember(editingPost?.id, initialDraft) {
    mutableStateOf(
      if (editingPost == null && initialDraft != null) {
        "Foto recortada del cartel y optimizada (WebP, máx. 720 px). Revisa antes de publicar."
      } else {
        null
      }
    )
  }
  var mediaModerationError by remember(editingPost?.id) { mutableStateOf<String?>(null) }
  var formError by remember(editingPost?.id) { mutableStateOf<String?>(null) }
  var moderationJob by remember { mutableStateOf<Job?>(null) }

  val existingPreviewBase64 = when {
    !keepExistingMedia || editingPost == null -> null
    editingPost.mediaType == "video" -> editingPost.thumbnailBase64 ?: editingPost.mediaBase64
    editingPost.mediaType == "image" -> editingPost.mediaBase64
    else -> null
  }
  val existingBitmap by produceState<Bitmap?>(initialValue = null, existingPreviewBase64, keepExistingMedia) {
    value = if (keepExistingMedia && !existingPreviewBase64.isNullOrBlank()) {
      withContext(Dispatchers.Default) {
        MediaHelper.decodeBase64Bitmap(existingPreviewBase64)
      }
    } else {
      null
    }
  }

  val activePreviewBitmap = when (val m = media) {
    is PreparedMedia.Image -> m.previewBitmap
    is PreparedMedia.Video -> m.previewBitmap
    null -> if (keepExistingMedia) existingBitmap else null
  }

  LaunchedEffect(activePreviewBitmap, category, animalType, isProcessingMedia, isModeratingMedia, isRotatingMedia) {
    if (isProcessingMedia || isModeratingMedia || isRotatingMedia) return@LaunchedEffect
    onSearchSimilar(
      activePreviewBitmap,
      category,
      animalType,
      pinLat,
      pinLng,
      title,
      description,
      editingPost?.id,
    )
  }

  LaunchedEffect(pinLat, pinLng, hasEditedLocation) {
    if (!hasEditedLocation) return@LaunchedEffect
    delay(350)
    locationLabel = LocationHelper.reverseGeocodeLabel(context, pinLat, pinLng)
  }

  val mediaPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      moderationJob?.cancel()
      moderationJob = scope.launch {
        isProcessingMedia = true
        isModeratingMedia = false
        mediaNote = null
        mediaModerationError = null
        formError = null
        try {
          val processed = MediaHelper.processPickedMedia(context, uri)
          isProcessingMedia = false
          if (processed == null) {
            mediaNote = "No se pudo leer el archivo seleccionado."
            return@launch
          }

          isModeratingMedia = true
          val previewBmp = when (processed) {
            is PreparedMedia.Image -> processed.previewBitmap
            is PreparedMedia.Video -> processed.previewBitmap
          }
          val moderation = ImageModerationService.moderateImage(
            bitmap = previewBmp,
            contextHint = "Reporte comunitario de ${category.labelEs} (${animalType.labelEs})",
          )

          moderation.fold(
            onSuccess = { outcome ->
              if (outcome.approved) {
                media = processed
                keepExistingMedia = false
                mediaNote = when (processed) {
                  is PreparedMedia.Video -> when {
                    processed.clipWasTooLargeForCloud ->
                      "El video superó el límite de carga; se compartirá su captura principal WebP verificada por IA."
                    processed.wasOptimized && processed.durationSec != null ->
                      "Video ajustado a ${processed.durationSec} s y optimizado para carga rápida."
                    else ->
                      "Video optimizado y verificado por IA para SafePet."
                  }
                  is PreparedMedia.Image ->
                    "Foto optimizada (WebP, máx. 720 px) y verificada por IA."
                }
              } else {
                media = null
                keepExistingMedia = false
                mediaModerationError = "Imagen eliminada por moderación IA: ${outcome.reasonEs}"
              }
            },
            onFailure = { err ->
              media = null
              mediaModerationError =
                err.localizedMessage ?: "No se pudo analizar la imagen con IA. Inténtalo de nuevo."
            },
          )
        } catch (e: CancellationException) {
          throw e
        } catch (t: Throwable) {
          media = null
          mediaModerationError =
            t.localizedMessage ?: "Ocurrió un error al procesar o analizar la imagen."
        } finally {
          isProcessingMedia = false
          isModeratingMedia = false
        }
      }
    }
  }

  if (showManualMapPicker) {
    ManualLocationPickerScreen(
      latitude = pinLat,
      longitude = pinLng,
      locationLabel = locationLabel,
      recenterNonce = recenterNonce,
      onCoordinatesChanged = { lat, lng ->
        pinLat = lat
        pinLng = lng
        isManualLocation = true
        hasEditedLocation = true
      },
      onUseGps = {
        onRequestRefreshGps { geo ->
          pinLat = geo.latitude
          pinLng = geo.longitude
          locationLabel = geo.label
          isManualLocation = false
          hasEditedLocation = true
          recenterNonce++
        }
      },
      onConfirm = { showManualMapPicker = false },
      onBack = { showManualMapPicker = false },
    )
    return
  }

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
      // Top header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
      ) {
        IconButton(
          onClick = { if (!isPublishing) onDismiss() },
          modifier = Modifier.testTag("close_publish_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Volver al mapa",
            tint = MaterialTheme.colorScheme.onSurface,
          )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (isEditMode) "Editar publicación" else "Nueva publicación",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = if (isEditMode) {
              "Actualiza los datos, ubicación o archivo de tu reporte"
            } else {
              "Comparte una alerta en el mapa comunitario"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Column(
        modifier = Modifier
          .weight(1f)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        // 1. Category selector
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "¿Qué deseas reportar?",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            PostCategory.entries.forEach { cat ->
              val style = categoryStyle(cat)
              val selected = category == cat
              Surface(
                color = if (selected) style.containerColor else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                  width = if (selected) 2.dp else 1.dp,
                  color = if (selected) style.contentColor else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                  .weight(1f)
                  .clickable { category = cat }
                  .testTag("category_card_${cat.key}"),
              ) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                ) {
                  Icon(
                    imageVector = style.icon,
                    contentDescription = null,
                    tint = style.contentColor,
                    modifier = Modifier.size(22.dp),
                  )
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    text = when (cat) {
                      PostCategory.LOST -> "Perdida"
                      PostCategory.FOUND -> "Encontrada"
                      PostCategory.ABUSE -> "Maltrato"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = style.contentColor,
                  )
                }
              }
            }
          }
        }

        // 2. Animal Type
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Animal",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            AnimalType.entries.forEach { type ->
              val selected = animalType == type
              FilterChip(
                selected = selected,
                onClick = { animalType = type },
                label = { Text(type.labelEs) },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Rounded.Pets,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                colors = FilterChipDefaults.filterChipColors(
                  containerColor = MaterialTheme.colorScheme.surface,
                  labelColor = MaterialTheme.colorScheme.onSurface,
                  iconColor = MaterialTheme.colorScheme.onSurface,
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
              )
            }
          }
        }

        if (isEditMode) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Estado del reporte",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = status == "active",
                onClick = { status = "active" },
                label = { Text("Activo") },
                colors = FilterChipDefaults.filterChipColors(
                  containerColor = MaterialTheme.colorScheme.surface,
                  labelColor = MaterialTheme.colorScheme.onSurface,
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                modifier = Modifier.testTag("edit_post_status_active"),
              )
              FilterChip(
                selected = status == "resolved",
                onClick = { status = "resolved" },
                label = { Text("Resuelto") },
                colors = FilterChipDefaults.filterChipColors(
                  containerColor = MaterialTheme.colorScheme.surface,
                  labelColor = MaterialTheme.colorScheme.onSurface,
                  selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
                modifier = Modifier.testTag("edit_post_status_resolved"),
              )
            }
          }
        }

        // 3. Location Card (GPS + Manual Pin Mover)
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(22.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Surface(
                color = if (isManualLocation) {
                  MaterialTheme.colorScheme.tertiaryContainer
                } else {
                  MaterialTheme.colorScheme.secondaryContainer
                },
                shape = RoundedCornerShape(50),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                  Icon(
                    imageVector = if (isManualLocation) Icons.Rounded.EditLocationAlt else Icons.Rounded.GpsFixed,
                    contentDescription = null,
                    tint = if (isManualLocation) {
                      MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                      MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    modifier = Modifier.size(14.dp),
                  )
                  Spacer(modifier = Modifier.width(5.dp))
                  Text(
                    text = if (isManualLocation) "Ubicación movida manualmente" else "Ubicación obtenida por GPS",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isManualLocation) {
                      MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                      MaterialTheme.colorScheme.onSecondaryContainer
                    },
                  )
                }
              }
            }

            Text(
              text = locationLabel.ifBlank {
                String.format(Locale.US, "%.4f, %.4f", pinLat, pinLng)
              },
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )

            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              OutlinedButton(
                onClick = {
                  onRequestRefreshGps { geo ->
                    pinLat = geo.latitude
                    pinLng = geo.longitude
                    locationLabel = geo.label
                    isManualLocation = false
                    hasEditedLocation = true
                  }
                },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Rounded.MyLocation,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Mi GPS", maxLines = 1)
              }

              Button(
                onClick = { showManualMapPicker = true },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.secondary,
                  contentColor = MaterialTheme.colorScheme.onSecondary,
                ),
                modifier = Modifier
                  .weight(1.3f)
                  .testTag("move_pin_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.EditLocationAlt,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Mover en mapa", maxLines = 1)
              }
            }
          }
        }

        // 4. Title & Description
        OutlinedTextField(
          value = title,
          onValueChange = { if (it.length <= 100) title = it },
          label = { Text("Título breve") },
          placeholder = {
            Text(
              when (category) {
                PostCategory.LOST -> "Ej: Perrito mestizo con collar celeste"
                PostCategory.FOUND -> "Ej: Gatita blanca encontrada sin placa"
                PostCategory.ABUSE -> "Ej: Perrito encadenado sin agua al sol"
              }
            )
          },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            focusedLabelColor = MaterialTheme.colorScheme.primary,
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            cursorColor = MaterialTheme.colorScheme.primary,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("publish_title_input"),
        )

        OutlinedTextField(
          value = description,
          onValueChange = { if (it.length <= 1000) description = it },
          label = { Text("Detalles, señas particulares o cómo ayudar") },
          placeholder = { Text("Describe rasgos, hora aproximada o información útil para la comunidad...") },
          minLines = 3,
          maxLines = 6,
          shape = RoundedCornerShape(16.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            focusedLabelColor = MaterialTheme.colorScheme.primary,
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            cursorColor = MaterialTheme.colorScheme.primary,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("publish_description_input"),
        )

        // 5. Photo or short video picker
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Foto o video corto (opcional)",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )

          if (media == null && !keepExistingMedia) {
            Surface(
              color = MaterialTheme.colorScheme.surface,
              shape = RoundedCornerShape(20.dp),
              border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !isProcessingMedia && !isModeratingMedia && !isRotatingMedia) {
                  mediaPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                  )
                }
                .testTag("attach_media_button"),
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(vertical = 20.dp, horizontal = 16.dp),
              ) {
                if (isProcessingMedia || isModeratingMedia) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                  ) {
                    CircularProgressIndicator(
                      color = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(22.dp),
                      strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                      text = if (isModeratingMedia) {
                        "Analizando imagen con IA..."
                      } else {
                        "Procesando archivo..."
                      },
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                  Spacer(modifier = Modifier.height(4.dp))
                  TextButton(
                    onClick = {
                      moderationJob?.cancel()
                      isProcessingMedia = false
                      isModeratingMedia = false
                      mediaModerationError = "Análisis cancelado. Selecciona otro archivo o reintenta."
                    },
                    modifier = Modifier.testTag("cancel_post_media_moderation_button"),
                  ) {
                    Text("Cancelar", color = MaterialTheme.colorScheme.primary)
                  }
                } else {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.AddPhotoAlternate,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                      text = "Adjuntar foto o video corto",
                      style = MaterialTheme.typography.labelLarge,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
              }
            }
          } else {
            val previewBmp = when (val m = media) {
              is PreparedMedia.Image -> m.previewBitmap
              is PreparedMedia.Video -> m.previewBitmap
              null -> existingBitmap
            }
            val isVideoPreview = media is PreparedMedia.Video ||
              (media == null && editingPost?.mediaType == "video")

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(200.dp)
                  .clip(RoundedCornerShape(20.dp))
                  .background(MaterialTheme.colorScheme.surfaceVariant),
              ) {
                if (previewBmp != null) {
                  Image(
                    bitmap = previewBmp.asImageBitmap(),
                    contentDescription = "Archivo adjunto",
                    contentScale = if (isVideoPreview) ContentScale.Crop else ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                  )
                }
                if (isVideoPreview) {
                  Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                      .align(Alignment.BottomStart)
                      .padding(12.dp),
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(
                        text = "Video adjunto",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                      )
                    }
                  }
                }
                IconButton(
                  onClick = {
                    moderationJob?.cancel()
                    isRotatingMedia = false
                    media = null
                    keepExistingMedia = false
                    mediaNote = null
                    mediaModerationError = null
                  },
                  modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .testTag("remove_post_media_button"),
                ) {
                  Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = CircleShape,
                    modifier = Modifier.size(34.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Quitar archivo",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
              }

              if (!isVideoPreview && previewBmp != null) {
                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  OutlinedButton(
                    onClick = {
                      moderationJob?.cancel()
                      moderationJob = scope.launch {
                        isRotatingMedia = true
                        mediaModerationError = null
                        formError = null
                        try {
                          val rotated = MediaHelper.rotateImageBitmap(previewBmp, degrees = 90f)
                          media = rotated
                          keepExistingMedia = false
                          mediaNote = "Foto rotada 90° y optimizada (WebP, máx. 720 px)."
                        } catch (e: CancellationException) {
                          throw e
                        } catch (t: Throwable) {
                          mediaModerationError =
                            t.localizedMessage ?: "No se pudo rotar la imagen. Inténtalo de nuevo."
                        } finally {
                          isRotatingMedia = false
                        }
                      }
                    },
                    enabled = !isProcessingMedia && !isModeratingMedia && !isRotatingMedia,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                      .weight(1f)
                      .defaultMinSize(minHeight = 48.dp)
                      .testTag("rotate_post_media_button"),
                  ) {
                    if (isRotatingMedia) {
                      CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Rotando...", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else {
                      Icon(
                        imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Rotar 90°", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                  }

                  OutlinedButton(
                    onClick = {
                      mediaPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                      )
                    },
                    enabled = !isProcessingMedia && !isModeratingMedia && !isRotatingMedia,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                      .weight(1f)
                      .defaultMinSize(minHeight = 48.dp)
                      .testTag("change_post_media_button"),
                  ) {
                    if (isProcessingMedia || isModeratingMedia) {
                      CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(
                        text = if (isModeratingMedia) "Analizando..." else "Procesando...",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    } else {
                      Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Cambiar foto", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                  }
                }
              } else {
                OutlinedButton(
                  onClick = {
                    mediaPicker.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                  },
                  enabled = !isProcessingMedia && !isModeratingMedia,
                  shape = RoundedCornerShape(50),
                  modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("change_post_media_button"),
                ) {
                  if (isProcessingMedia || isModeratingMedia) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isModeratingMedia) "Analizando imagen con IA..." else "Procesando archivo...")
                  } else {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cambiar foto o video")
                  }
                }
              }
            }
          }

          if (mediaModerationError != null) {
            Surface(
              color = MaterialTheme.colorScheme.errorContainer,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("post_media_moderation_error"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Shield,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = mediaModerationError!!,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  style = MaterialTheme.typography.bodySmall,
                )
              }
            }
          } else if (mediaNote != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              if (media != null) {
                Icon(
                  imageVector = Icons.Rounded.VerifiedUser,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
              }
              Text(
                text = mediaNote!!,
                style = MaterialTheme.typography.bodySmall,
                color = if (media != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
              )
            }
          }
        }

        SimilarPetsRecommendationSection(
          state = similarState,
          sourceCategory = category,
          isDraftMode = true,
          onSelectMatch = onOpenSimilarPost,
          onRetry = {
            onSearchSimilar(
              activePreviewBitmap,
              category,
              animalType,
              pinLat,
              pinLng,
              title,
              description,
              editingPost?.id,
            )
          },
        )

        if (formError != null) {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = formError!!,
              color = MaterialTheme.colorScheme.onErrorContainer,
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.padding(12.dp),
            )
          }
        }

        Spacer(modifier = Modifier.height(8.dp))
      }

      // Bottom Submit Action
      Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Button(
          onClick = {
            val cleanTitle = title.trim()
            val cleanDesc = description.trim()
            when {
              cleanTitle.length < 3 -> formError = "Escribe un título de al menos 3 caracteres."
              cleanDesc.length < 5 -> formError = "Escribe una descripción breve (mínimo 5 caracteres)."
              else -> {
                formError = null
                val targetPost = editingPost
                if (targetPost != null && onSaveEdit != null) {
                  val (outType, outMedia, outThumb) = when (val m = media) {
                    is PreparedMedia.Image -> Triple("image", m.base64, null)
                    is PreparedMedia.Video -> Triple("video", m.videoBase64, m.thumbnailBase64)
                    null -> if (keepExistingMedia) {
                      Triple(targetPost.mediaType, targetPost.mediaBase64, targetPost.thumbnailBase64)
                    } else {
                      Triple("none", null, null)
                    }
                  }
                  onSaveEdit(
                    targetPost.id,
                    category,
                    animalType,
                    cleanTitle,
                    cleanDesc,
                    status,
                    pinLat,
                    pinLng,
                    locationLabel,
                    isManualLocation,
                    outType,
                    outMedia,
                    outThumb,
                  )
                } else {
                  onPublish(
                    category,
                    animalType,
                    cleanTitle,
                    cleanDesc,
                    pinLat,
                    pinLng,
                    locationLabel,
                    isManualLocation,
                    media,
                  )
                }
              }
            }
          },
          enabled = !isPublishing && !isProcessingMedia && !isModeratingMedia && !isRotatingMedia,
          shape = RoundedCornerShape(50),
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .height(54.dp)
            .testTag("submit_publish_button"),
        ) {
          if (isPublishing) {
            CircularProgressIndicator(
              modifier = Modifier.size(22.dp),
              color = MaterialTheme.colorScheme.onPrimary,
              strokeWidth = 2.5.dp,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(if (isEditMode) "Guardando cambios..." else "Publicando en el mapa...")
          } else {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = when {
                isProcessingMedia || isModeratingMedia || isRotatingMedia -> "Validando archivo..."
                isEditMode -> "Guardar cambios"
                else -> "Publicar en el mapa"
              },
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun ManualLocationPickerScreen(
  latitude: Double,
  longitude: Double,
  locationLabel: String,
  recenterNonce: Int,
  onCoordinatesChanged: (Double, Double) -> Unit,
  onUseGps: () -> Unit,
  onConfirm: () -> Unit,
  onBack: () -> Unit,
) {
  Box(modifier = Modifier.fillMaxSize()) {
    InteractivePinPickerMap(
      initialLatitude = latitude,
      initialLongitude = longitude,
      recenterNonce = recenterNonce,
      onCoordinatesChanged = onCoordinatesChanged,
      modifier = Modifier.fillMaxSize(),
    )

    // Top bar
    Surface(
      color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
      shape = RoundedCornerShape(24.dp),
      shadowElevation = 6.dp,
      modifier = Modifier
        .align(Alignment.TopCenter)
        .statusBarsPadding()
        .padding(horizontal = 16.dp, vertical = 12.dp)
        .fillMaxWidth(),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
      ) {
        IconButton(onClick = onBack) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Volver",
            tint = MaterialTheme.colorScheme.onSurface,
          )
        }
        Text(
          text = "Mueve el mapa para ubicar el pin",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onUseGps) {
          Icon(
            imageVector = Icons.Rounded.MyLocation,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text("GPS")
        }
      }
    }

    // Bottom confirm card
    Surface(
      color = MaterialTheme.colorScheme.background,
      shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
      shadowElevation = 12.dp,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier
          .navigationBarsPadding()
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Ubicación seleccionada",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = locationLabel.ifBlank {
            String.format(Locale.US, "%.4f, %.4f", latitude, longitude)
          },
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Button(
          onClick = onConfirm,
          shape = RoundedCornerShape(50),
          modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("confirm_manual_location_button"),
        ) {
          Icon(imageVector = Icons.Rounded.Check, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Confirmar esta ubicación")
        }
      }
    }
  }
}
