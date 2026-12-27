package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.core.content.FileProvider
import com.example.ai.PosterScanResult
import com.example.ai.PosterScannerService
import com.example.ai.ScannedPostDraft
import com.example.data.model.AnimalType
import com.example.data.model.PostCategory
import com.example.util.GeoPointData
import com.example.util.LocationHelper
import com.example.util.MediaHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

private sealed interface PosterScanStep {
  data object Capture : PosterScanStep
  data class Analyzing(val posterBitmap: Bitmap) : PosterScanStep
  data class Error(val message: String, val posterBitmap: Bitmap?) : PosterScanStep
  data class Review(val result: PosterScanResult) : PosterScanStep
}

@Composable
fun PosterScannerSheet(
  initialLocation: GeoPointData?,
  onUseDraft: (ScannedPostDraft) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var step by remember { mutableStateOf<PosterScanStep>(PosterScanStep.Capture) }
  var scanJob by remember { mutableStateOf<Job?>(null) }
  var pendingCameraFile by remember { mutableStateOf<File?>(null) }
  var isFinalizingDraft by remember { mutableStateOf(false) }

  BackHandler {
    if (!isFinalizingDraft) {
      scanJob?.cancel()
      onDismiss()
    }
  }

  fun startPosterAnalysis(bitmap: Bitmap) {
    scanJob?.cancel()
    step = PosterScanStep.Analyzing(bitmap)
    scanJob = scope.launch {
      try {
        val result = PosterScannerService.scanPoster(bitmap)
        result.fold(
          onSuccess = { scanResult ->
            step = PosterScanStep.Review(scanResult)
          },
          onFailure = { err ->
            step = PosterScanStep.Error(
              message = err.localizedMessage ?: "No se pudo leer el cartel.",
              posterBitmap = bitmap,
            )
          },
        )
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        step = PosterScanStep.Error(
          message = t.localizedMessage ?: "Ocurrió un error al analizar el cartel.",
          posterBitmap = bitmap,
        )
      }
    }
  }

  fun processPosterUri(uri: Uri, deleteFileAfter: File? = null) {
    scanJob?.cancel()
    scanJob = scope.launch {
      try {
        val bitmap = MediaHelper.decodeOrientedBitmap(context, uri, maxDimension = 1600)
        runCatching { deleteFileAfter?.delete() }
        if (bitmap == null) {
          step = PosterScanStep.Error(
            message = "No se pudo abrir la foto seleccionada. Intenta con otra imagen.",
            posterBitmap = null,
          )
        } else {
          startPosterAnalysis(bitmap)
        }
      } catch (e: CancellationException) {
        runCatching { deleteFileAfter?.delete() }
        throw e
      } catch (t: Throwable) {
        runCatching { deleteFileAfter?.delete() }
        step = PosterScanStep.Error(
          message = t.localizedMessage ?: "No se pudo procesar la foto.",
          posterBitmap = null,
        )
      }
    }
  }

  val cameraLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicture(),
  ) { success ->
    val tempFile = pendingCameraFile
    pendingCameraFile = null
    if (success && tempFile != null && tempFile.exists()) {
      processPosterUri(Uri.fromFile(tempFile), deleteFileAfter = tempFile)
    } else {
      runCatching { tempFile?.delete() }
    }
  }

  val galleryLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      processPosterUri(uri)
    }
  }

  fun launchSystemCamera() {
    runCatching {
      val tempFile = MediaHelper.createPosterScanTempFile(context)
      val contentUri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        tempFile,
      )
      pendingCameraFile = tempFile
      cameraLauncher.launch(contentUri)
    }.onFailure { err ->
      pendingCameraFile = null
      step = PosterScanStep.Error(
        message = "No se pudo abrir la cámara (${err.localizedMessage ?: "error"}). Puedes elegir una foto de tu galería.",
        posterBitmap = null,
      )
    }
  }

  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier = Modifier
      .fillMaxSize()
      .imePadding()
      .testTag("poster_scanner_sheet"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
    ) {
      // Header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
      ) {
        IconButton(
          onClick = {
            if (!isFinalizingDraft) {
              scanJob?.cancel()
              onDismiss()
            }
          },
          modifier = Modifier.testTag("close_poster_scanner_button"),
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
            text = "Escanear cartel",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = when (step) {
              is PosterScanStep.Capture -> "Convierte un afiche callejero en publicación"
              is PosterScanStep.Analyzing -> "Leyendo texto y detectando fotos..."
              is PosterScanStep.Error -> "No se pudo completar la lectura"
              is PosterScanStep.Review -> "Revisa los datos y elige la mejor foto"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      when (val current = step) {
        is PosterScanStep.Capture -> {
          PosterCaptureContent(
            onTakePhoto = { launchSystemCamera() },
            onPickFromGallery = {
              galleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
          )
        }

        is PosterScanStep.Analyzing -> {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .padding(horizontal = 24.dp, vertical = 20.dp),
          ) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
              Image(
                bitmap = current.posterBitmap.asImageBitmap(),
                contentDescription = "Cartel escaneado",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
              )
            }

            Surface(
              color = MaterialTheme.colorScheme.surface,
              shape = RoundedCornerShape(20.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("poster_analyzing_card"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp),
              ) {
                CircularProgressIndicator(
                  color = MaterialTheme.colorScheme.primary,
                  strokeWidth = 3.dp,
                  modifier = Modifier.size(26.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Leyendo datos y recortando fotos...",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "Separamos el texto, dirección, teléfonos y cada foto de la mascota.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            TextButton(
              onClick = {
                scanJob?.cancel()
                step = PosterScanStep.Capture
              },
              modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .testTag("cancel_poster_scan_button"),
            ) {
              Text("Cancelar análisis", color = MaterialTheme.colorScheme.primary)
            }
          }
        }

        is PosterScanStep.Error -> {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .padding(horizontal = 24.dp, vertical = 24.dp),
          ) {
            if (current.posterBitmap != null) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(220.dp)
                  .clip(RoundedCornerShape(22.dp))
                  .background(MaterialTheme.colorScheme.surfaceVariant),
              ) {
                Image(
                  bitmap = current.posterBitmap.asImageBitmap(),
                  contentDescription = "Cartel capturado",
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.fillMaxSize(),
                )
              }
            }

            Surface(
              color = MaterialTheme.colorScheme.errorContainer,
              shape = RoundedCornerShape(18.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("poster_scan_error_card"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(16.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Shield,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.size(22.dp),
                )
                Text(
                  text = current.message,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
            }

            if (current.posterBitmap != null) {
              Button(
                onClick = { startPosterAnalysis(current.posterBitmap) },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(50.dp)
                  .testTag("retry_poster_scan_button"),
              ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Reintentar lectura")
              }
            }

            OutlinedButton(
              onClick = { step = PosterScanStep.Capture },
              shape = RoundedCornerShape(50),
              modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            ) {
              Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Tomar o elegir otra foto")
            }
          }
        }

        is PosterScanStep.Review -> {
          PosterScanReviewContent(
            result = current.result,
            isFinalizing = isFinalizingDraft,
            onRescan = { step = PosterScanStep.Capture },
            onConfirmDraft = { category, animalType, title, description, locationText, selectedBitmap ->
              isFinalizingDraft = true
              scope.launch {
                try {
                  val preparedImage = MediaHelper.prepareImageFromBitmap(selectedBitmap)
                  val geocoded = if (locationText.isNotBlank()) {
                    LocationHelper.forwardGeocodeAddress(context, locationText)
                  } else {
                    null
                  }
                  val finalGeo = geocoded ?: initialLocation?.let { base ->
                    if (locationText.isNotBlank()) base.copy(label = locationText) else base
                  }
                  onUseDraft(
                    ScannedPostDraft(
                      category = category,
                      animalType = animalType,
                      title = title,
                      description = description,
                      locationGeo = finalGeo,
                      isManualLocation = geocoded != null,
                      media = preparedImage,
                    )
                  )
                } finally {
                  isFinalizingDraft = false
                }
              }
            },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}

@Composable
private fun PosterCaptureContent(
  onTakePhoto: () -> Unit,
  onPickFromGallery: () -> Unit,
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(18.dp),
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 20.dp, vertical = 14.dp),
  ) {
    Surface(
      color = MaterialTheme.colorScheme.surfaceVariant,
      shape = RoundedCornerShape(26.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(24.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(68.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        ) {
          Icon(
            imageVector = Icons.Rounded.DocumentScanner,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(34.dp),
          )
        }
        Text(
          text = "Digitaliza un cartel de tu barrio",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "Toma una foto del afiche. Leeremos el texto automáticamente y recortaremos cada foto de la mascota para que elijas la mejor antes de publicar.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }

    Button(
      onClick = onTakePhoto,
      shape = RoundedCornerShape(50),
      colors = ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
      ),
      modifier = Modifier
        .fillMaxWidth()
        .height(56.dp)
        .testTag("poster_take_photo_button"),
    ) {
      Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(22.dp))
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = "Tomar foto del cartel",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
      )
    }

    OutlinedButton(
      onClick = onPickFromGallery,
      shape = RoundedCornerShape(50),
      border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
      colors = ButtonDefaults.outlinedButtonColors(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
      ),
      modifier = Modifier
        .fillMaxWidth()
        .height(54.dp)
        .testTag("poster_pick_gallery_button"),
    ) {
      Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = "Elegir foto de la galería",
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
      )
    }

    Surface(
      color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
      shape = RoundedCornerShape(18.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(16.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Consejos para un buen escaneo",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
          )
        }
        Text(
          text = "• Acércate lo suficiente para que las letras y fotos se vean nítidas.\n• Encuadra el cartel completo, incluyendo dirección y contacto.\n• Evita sombras fuertes o reflejos directos del flash.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PosterScanReviewContent(
  result: PosterScanResult,
  isFinalizing: Boolean,
  onRescan: () -> Unit,
  onConfirmDraft: (
    category: PostCategory,
    animalType: AnimalType,
    title: String,
    description: String,
    locationText: String,
    selectedBitmap: Bitmap,
  ) -> Unit,
  modifier: Modifier = Modifier,
) {
  val parsed = result.parsed
  var selectedCropId by remember(result) {
    mutableStateOf(result.crops.firstOrNull()?.id ?: "")
  }
  var category by remember(result) { mutableStateOf(parsed.category) }
  var animalType by remember(result) { mutableStateOf(parsed.animalType) }
  var title by remember(result) { mutableStateOf(parsed.suggestedTitle) }
  var descriptionBody by remember(result) { mutableStateOf(parsed.descriptionBody) }
  var locationText by remember(result) { mutableStateOf(parsed.locationText) }
  var phonesText by remember(result) {
    mutableStateOf(parsed.contactPhones.joinToString(" • "))
  }
  var includePhones by remember(result) { mutableStateOf(false) }

  val selectedCrop = result.crops.firstOrNull { it.id == selectedCropId } ?: result.crops.firstOrNull()
  val detectedCropCount = result.crops.count { !it.isFullPoster }

  Column(modifier = modifier.fillMaxWidth()) {
    Column(
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
      // Selected crop large preview
      if (selectedCrop != null) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
          Image(
            bitmap = selectedCrop.bitmap.asImageBitmap(),
            contentDescription = selectedCrop.labelEs,
            contentScale = if (selectedCrop.isFullPoster) ContentScale.Fit else ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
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
                imageVector = Icons.Rounded.Crop,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp),
              )
              Spacer(modifier = Modifier.width(5.dp))
              Text(
                text = selectedCrop.labelEs,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
              )
            }
          }
        }
      }

      // Cropped photo selector strip
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = if (detectedCropCount > 1) {
            "Detectamos $detectedCropCount fotos — elige la mejor:"
          } else if (detectedCropCount == 1) {
            "Foto recortada del cartel"
          } else {
            "Imagen del cartel"
          },
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )

        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        ) {
          result.crops.forEach { crop ->
            val selected = crop.id == selectedCrop?.id
            Surface(
              shape = RoundedCornerShape(16.dp),
              border = BorderStroke(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
              ),
              color = MaterialTheme.colorScheme.surface,
              modifier = Modifier
                .width(92.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable { selectedCropId = crop.id }
                .testTag("poster_crop_option_${crop.id}"),
            ) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                  Image(
                    bitmap = crop.bitmap.asImageBitmap(),
                    contentDescription = crop.labelEs,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                  )
                  if (selected) {
                    Surface(
                      color = MaterialTheme.colorScheme.primary,
                      shape = CircleShape,
                      modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(20.dp),
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Icon(
                          imageVector = Icons.Rounded.Check,
                          contentDescription = "Seleccionada",
                          tint = MaterialTheme.colorScheme.onPrimary,
                          modifier = Modifier.size(13.dp),
                        )
                      }
                    }
                  }
                }
                Text(
                  text = crop.labelEs,
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  ),
                  color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                )
              }
            }
          }
        }
      }

      // Category & Animal pills
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Categoría y tipo de mascota",
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf(PostCategory.LOST, PostCategory.FOUND).forEach { cat ->
            FilterChip(
              selected = category == cat,
              onClick = { category = cat },
              label = { Text(if (cat == PostCategory.LOST) "Perdida" else "Encontrada") },
              colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surface,
                labelColor = MaterialTheme.colorScheme.onSurface,
                selectedContainerColor = if (cat == PostCategory.LOST) {
                  MaterialTheme.colorScheme.tertiaryContainer
                } else {
                  MaterialTheme.colorScheme.secondaryContainer
                },
                selectedLabelColor = if (cat == PostCategory.LOST) {
                  MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                  MaterialTheme.colorScheme.onSecondaryContainer
                },
              ),
            )
          }
          AnimalType.entries.forEach { animal ->
            FilterChip(
              selected = animalType == animal,
              onClick = { animalType = animal },
              label = { Text(animal.labelEs) },
              leadingIcon = {
                Icon(Icons.Rounded.Pets, contentDescription = null, modifier = Modifier.size(14.dp))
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

      // Extracted editable fields
      OutlinedTextField(
        value = title,
        onValueChange = { if (it.length <= 100) title = it },
        label = { Text("Título sugerido") },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = MaterialTheme.colorScheme.surface,
          unfocusedContainerColor = MaterialTheme.colorScheme.surface,
          focusedTextColor = MaterialTheme.colorScheme.onSurface,
          unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("poster_review_title_input"),
      )

      OutlinedTextField(
        value = descriptionBody,
        onValueChange = { if (it.length <= 800) descriptionBody = it },
        label = { Text("Detalles leídos del cartel") },
        minLines = 3,
        maxLines = 6,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = MaterialTheme.colorScheme.surface,
          unfocusedContainerColor = MaterialTheme.colorScheme.surface,
          focusedTextColor = MaterialTheme.colorScheme.onSurface,
          unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("poster_review_description_input"),
      )

      OutlinedTextField(
        value = locationText,
        onValueChange = { if (it.length <= 160) locationText = it },
        label = { Text("Dirección o sector detectado") },
        leadingIcon = {
          Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        supportingText = {
          Text("Intentaremos ubicar el pin automáticamente en esta dirección (podrás ajustarlo).")
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = MaterialTheme.colorScheme.surface,
          unfocusedContainerColor = MaterialTheme.colorScheme.surface,
          focusedTextColor = MaterialTheme.colorScheme.onSurface,
          unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("poster_review_location_input"),
      )

      // Privacy & editable contact phones section
      if (parsed.contactPhones.isNotEmpty() || phonesText.isNotBlank()) {
        Surface(
          color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
          shape = RoundedCornerShape(18.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.25f)),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("poster_phones_privacy_card"),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.PrivacyTip,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = "Aviso de privacidad — Teléfonos detectados",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onTertiaryContainer,
              )
            }
            Text(
              text = "Por privacidad, SafePet recomienda coordinar mediante comentarios o chat interno antes de publicar teléfonos personales. Puedes editarlos o decidir si incluirlos.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            OutlinedTextField(
              value = phonesText,
              onValueChange = { if (it.length <= 120) phonesText = it },
              label = { Text("Teléfonos del cartel (editable)") },
              singleLine = true,
              shape = RoundedCornerShape(14.dp),
              colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("poster_review_phones_input"),
            )
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable { includePhones = !includePhones },
            ) {
              Text(
                text = "Incluir teléfonos en la descripción pública",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.weight(1f),
              )
              Switch(
                checked = includePhones,
                onCheckedChange = { includePhones = it },
                colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("poster_include_phones_switch"),
              )
            }
          }
        }
      }

      TextButton(
        onClick = onRescan,
        enabled = !isFinalizing,
        modifier = Modifier
          .align(Alignment.CenterHorizontally)
          .defaultMinSize(minHeight = 48.dp),
      ) {
        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Escanear otro cartel", color = MaterialTheme.colorScheme.onSurfaceVariant)
      }

      Spacer(modifier = Modifier.height(6.dp))
    }

    // Bottom confirm footer
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shadowElevation = 8.dp,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Button(
        onClick = {
          val targetBitmap = selectedCrop?.bitmap ?: return@Button
          val assembledDescription = PosterScannerService.buildDraftDescription(
            descriptionBody = descriptionBody,
            rewardMentioned = parsed.rewardMentioned,
            includePhones = includePhones,
            phonesText = phonesText,
            locationText = locationText,
          )
          onConfirmDraft(
            category,
            animalType,
            title.trim().ifBlank { parsed.suggestedTitle },
            assembledDescription,
            locationText.trim(),
            targetBitmap,
          )
        },
        enabled = !isFinalizing && selectedCrop != null,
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
          .testTag("poster_use_draft_button"),
      ) {
        if (isFinalizing) {
          CircularProgressIndicator(
            color = MaterialTheme.colorScheme.onPrimary,
            strokeWidth = 2.5.dp,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text("Preparando borrador...")
        } else {
          Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(20.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Usar estos datos y revisar",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          )
        }
      }
    }
  }
}
