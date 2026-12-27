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
import androidx.compose.foundation.layout.aspectRatio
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
import com.example.data.model.AdoptionAnimalType
import com.example.data.model.AdoptionPost
import com.example.data.model.PetAgeGroup
import com.example.data.model.PetSex
import com.example.data.model.PetSize
import com.example.ui.theme.DarkLavenderContainer
import com.example.ui.theme.DarkLavenderInk
import com.example.ui.theme.LavenderDeepInk
import com.example.ui.theme.LavenderPastel
import com.example.ui.theme.LocalIsDarkTheme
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
fun PublishAdoptionSheet(
  initialLocation: GeoPointData,
  isGpsAcquired: Boolean,
  isPublishing: Boolean,
  editingAdoption: AdoptionPost? = null,
  onRequestRefreshGps: (onResult: (GeoPointData) -> Unit) -> Unit,
  onPublish: (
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
  ) -> Unit,
  onSaveEdit: ((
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
  ) -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val isEditMode = editingAdoption != null
  val isDark = LocalIsDarkTheme.current

  var showManualMapPicker by remember { mutableStateOf(false) }

  BackHandler {
    if (showManualMapPicker) {
      showManualMapPicker = false
    } else if (!isPublishing) {
      onDismiss()
    }
  }

  var petName by remember(editingAdoption?.id) { mutableStateOf(editingAdoption?.petName.orEmpty()) }
  var breed by remember(editingAdoption?.id) { mutableStateOf(editingAdoption?.breed.orEmpty()) }
  var description by remember(editingAdoption?.id) { mutableStateOf(editingAdoption?.description.orEmpty()) }
  var animalType by remember(editingAdoption?.id) {
    mutableStateOf(editingAdoption?.animalKind ?: AdoptionAnimalType.DOG)
  }
  var sex by remember(editingAdoption?.id) {
    mutableStateOf(editingAdoption?.petSex ?: PetSex.FEMALE)
  }
  var ageGroup by remember(editingAdoption?.id) {
    mutableStateOf(editingAdoption?.petAgeGroup ?: PetAgeGroup.PUPPY)
  }
  var size by remember(editingAdoption?.id) {
    mutableStateOf(editingAdoption?.petSize ?: PetSize.MEDIUM)
  }
  var vaccinated by remember(editingAdoption?.id) { mutableStateOf(editingAdoption?.vaccinated ?: false) }
  var sterilized by remember(editingAdoption?.id) { mutableStateOf(editingAdoption?.sterilized ?: false) }
  var status by remember(editingAdoption?.id) {
    mutableStateOf(editingAdoption?.status?.takeIf { it in listOf("available", "adopted") } ?: "available")
  }

  var pinLat by remember(editingAdoption?.id) {
    mutableDoubleStateOf(editingAdoption?.latitude ?: initialLocation.latitude)
  }
  var pinLng by remember(editingAdoption?.id) {
    mutableDoubleStateOf(editingAdoption?.longitude ?: initialLocation.longitude)
  }
  var locationLabel by remember(editingAdoption?.id) {
    mutableStateOf(editingAdoption?.locationLabel ?: initialLocation.label)
  }
  var isManualLocation by remember(editingAdoption?.id) {
    mutableStateOf(editingAdoption?.manualLocation ?: !isGpsAcquired)
  }
  var hasEditedLocation by remember(editingAdoption?.id) { mutableStateOf(editingAdoption == null) }
  var recenterNonce by remember { mutableIntStateOf(0) }

  var pickedImage by remember(editingAdoption?.id) { mutableStateOf<PreparedMedia.Image?>(null) }
  var keepExistingPhoto by remember(editingAdoption?.id) {
    mutableStateOf(editingAdoption?.photoBase64?.isNotBlank() == true)
  }
  var isProcessingPhoto by remember { mutableStateOf(false) }
  var isModeratingPhoto by remember { mutableStateOf(false) }
  var isRotatingPhoto by remember(editingAdoption?.id) { mutableStateOf(false) }
  var photoModerationError by remember(editingAdoption?.id) { mutableStateOf<String?>(null) }
  var photoVerifiedNotice by remember(editingAdoption?.id) { mutableStateOf(false) }
  var formError by remember(editingAdoption?.id) { mutableStateOf<String?>(null) }
  var moderationJob by remember { mutableStateOf<Job?>(null) }

  val existingPhotoBitmap by produceState<Bitmap?>(
    initialValue = null,
    editingAdoption?.photoBase64,
    keepExistingPhoto,
  ) {
    value = if (keepExistingPhoto && !editingAdoption?.photoBase64.isNullOrBlank()) {
      withContext(Dispatchers.Default) {
        MediaHelper.decodeBase64Bitmap(editingAdoption?.photoBase64)
      }
    } else {
      null
    }
  }

  LaunchedEffect(pinLat, pinLng, hasEditedLocation) {
    if (!hasEditedLocation) return@LaunchedEffect
    delay(350)
    locationLabel = LocationHelper.reverseGeocodeLabel(context, pinLat, pinLng)
  }

  val photoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      moderationJob?.cancel()
      moderationJob = scope.launch {
        isProcessingPhoto = true
        isModeratingPhoto = false
        photoModerationError = null
        photoVerifiedNotice = false
        formError = null
        try {
          val processed = MediaHelper.processPickedMedia(context, uri)
          isProcessingPhoto = false
          if (processed !is PreparedMedia.Image) {
            formError = "Selecciona una foto válida de la mascota."
            return@launch
          }

          isModeratingPhoto = true
          val moderation = ImageModerationService.moderateImage(
            bitmap = processed.previewBitmap,
            contextHint = "Mascota en adopción (${animalType.labelEs})",
          )

          moderation.fold(
            onSuccess = { outcome ->
              if (outcome.approved) {
                pickedImage = processed
                keepExistingPhoto = false
                photoVerifiedNotice = true
                photoModerationError = null
              } else {
                pickedImage = null
                keepExistingPhoto = false
                photoVerifiedNotice = false
                photoModerationError = "Foto eliminada por moderación IA: ${outcome.reasonEs}"
              }
            },
            onFailure = { err ->
              pickedImage = null
              photoVerifiedNotice = false
              photoModerationError =
                err.localizedMessage ?: "No se pudo verificar la foto con la IA. Inténtalo de nuevo."
            },
          )
        } catch (e: CancellationException) {
          throw e
        } catch (t: Throwable) {
          pickedImage = null
          photoVerifiedNotice = false
          photoModerationError =
            t.localizedMessage ?: "Ocurrió un error al procesar o analizar la fotografía."
        } finally {
          isProcessingPhoto = false
          isModeratingPhoto = false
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
          modifier = Modifier.testTag("close_publish_adoption_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Volver a adopciones",
            tint = MaterialTheme.colorScheme.onSurface,
          )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (isEditMode) "Editar adopción" else "Dar en adopción",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = if (isEditMode) {
              "Actualiza la fotografía, ficha o ubicación de la mascota"
            } else {
              "Sube una foto y ayuda a encontrarle un hogar responsable"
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
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // 1. Required Photo Card
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Foto principal (obligatoria)",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          val activePreviewBmp = pickedImage?.previewBitmap ?: existingPhotoBitmap
          if (pickedImage == null && !keepExistingPhoto) {
            Surface(
              color = MaterialTheme.colorScheme.surface,
              shape = RoundedCornerShape(22.dp),
              border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .clickable(enabled = !isProcessingPhoto && !isModeratingPhoto && !isRotatingPhoto) {
                  photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                }
                .testTag("pick_adoption_photo_button"),
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(16.dp),
              ) {
                if (isProcessingPhoto || isModeratingPhoto) {
                  CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(28.dp),
                  )
                  Spacer(modifier = Modifier.height(8.dp))
                  Text(
                    text = if (isModeratingPhoto) {
                      "Analizando fotografía con IA..."
                    } else {
                      "Optimizando fotografía..."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Spacer(modifier = Modifier.height(6.dp))
                  TextButton(
                    onClick = {
                      moderationJob?.cancel()
                      isProcessingPhoto = false
                      isModeratingPhoto = false
                      photoModerationError = "Análisis cancelado. Selecciona otra foto o vuelve a intentarlo."
                    },
                    modifier = Modifier.testTag("cancel_adoption_photo_moderation_button"),
                  ) {
                    Text(
                      text = "Cancelar",
                      color = MaterialTheme.colorScheme.primary,
                      style = MaterialTheme.typography.labelLarge,
                    )
                  }
                } else {
                  Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(36.dp),
                  )
                  Spacer(modifier = Modifier.height(8.dp))
                  Text(
                    text = "Elegir foto de la galería",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary,
                  )
                  Text(
                    text = "La IA verificará que sea apropiada y de una mascota",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .aspectRatio(1.25f)
                  .clip(RoundedCornerShape(22.dp))
                  .background(MaterialTheme.colorScheme.surfaceVariant),
              ) {
                if (activePreviewBmp != null) {
                  Image(
                    bitmap = activePreviewBmp.asImageBitmap(),
                    contentDescription = "Foto seleccionada",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                  )
                }
                IconButton(
                  onClick = {
                    moderationJob?.cancel()
                    isRotatingPhoto = false
                    pickedImage = null
                    keepExistingPhoto = false
                    photoVerifiedNotice = false
                    photoModerationError = null
                  },
                  modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .testTag("remove_adoption_photo_button"),
                ) {
                  Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = CircleShape,
                    modifier = Modifier.size(36.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Quitar foto",
                        tint = Color.White,
                      )
                    }
                  }
                }
              }

              if (activePreviewBmp != null) {
                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  OutlinedButton(
                    onClick = {
                      moderationJob?.cancel()
                      moderationJob = scope.launch {
                        isRotatingPhoto = true
                        photoModerationError = null
                        formError = null
                        try {
                          val rotated = MediaHelper.rotateImageBitmap(activePreviewBmp, degrees = 90f)
                          pickedImage = rotated
                          keepExistingPhoto = false
                          photoVerifiedNotice = true
                        } catch (e: CancellationException) {
                          throw e
                        } catch (t: Throwable) {
                          photoModerationError =
                            t.localizedMessage ?: "No se pudo rotar la fotografía. Inténtalo de nuevo."
                        } finally {
                          isRotatingPhoto = false
                        }
                      }
                    },
                    enabled = !isProcessingPhoto && !isModeratingPhoto && !isRotatingPhoto,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                      .weight(1f)
                      .defaultMinSize(minHeight = 48.dp)
                      .testTag("rotate_adoption_photo_button"),
                  ) {
                    if (isRotatingPhoto) {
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
                      photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                      )
                    },
                    enabled = !isProcessingPhoto && !isModeratingPhoto && !isRotatingPhoto,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                      .weight(1f)
                      .defaultMinSize(minHeight = 48.dp)
                      .testTag("change_adoption_photo_button"),
                  ) {
                    if (isProcessingPhoto || isModeratingPhoto) {
                      CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(
                        text = if (isModeratingPhoto) "Analizando..." else "Optimizando...",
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
                    photoPicker.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                  },
                  enabled = !isProcessingPhoto && !isModeratingPhoto,
                  shape = RoundedCornerShape(50),
                  modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("change_adoption_photo_button"),
                ) {
                  if (isProcessingPhoto || isModeratingPhoto) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isModeratingPhoto) "Analizando fotografía con IA..." else "Optimizando fotografía...")
                  } else {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cambiar foto")
                  }
                }
              }
            }
          }

          if (photoModerationError != null) {
            Surface(
              color = MaterialTheme.colorScheme.errorContainer,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("adoption_photo_moderation_error"),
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
                  text = photoModerationError!!,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  style = MaterialTheme.typography.bodySmall,
                )
              }
            }
          } else if (photoVerifiedNotice && pickedImage != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(15.dp),
              )
              Spacer(modifier = Modifier.width(5.dp))
              Text(
                text = "Foto optimizada (WebP, máx. 720 px) y verificada por IA.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
              )
            }
          }
        }

        // 2. Pet Name & Optional Breed
        OutlinedTextField(
          value = petName,
          onValueChange = { if (it.length <= 60) petName = it },
          label = { Text("Nombre de la mascota") },
          placeholder = { Text("Ej: Luna, Simón, Copito") },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            focusedLabelColor = MaterialTheme.colorScheme.secondary,
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            cursorColor = MaterialTheme.colorScheme.secondary,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("adoption_pet_name_input"),
        )

        OutlinedTextField(
          value = breed,
          onValueChange = { if (it.length <= 60) breed = it },
          label = { Text("Raza o mezcla (opcional)") },
          placeholder = { Text("Ej: Mestizo, Siamés, Quiltro") },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            focusedLabelColor = MaterialTheme.colorScheme.secondary,
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            cursorColor = MaterialTheme.colorScheme.secondary,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("adoption_breed_input"),
        )

        // 3. Species
        SelectorChipSection(
          title = "Tipo de mascota",
          options = AdoptionAnimalType.entries,
          selected = animalType,
          labelOf = { it.labelEs },
          onSelect = { animalType = it },
          chipColor = MaterialTheme.colorScheme.secondaryContainer,
          chipInk = MaterialTheme.colorScheme.onSecondaryContainer,
        )

        // 4. Sex
        SelectorChipSection(
          title = "Sexo",
          options = PetSex.entries,
          selected = sex,
          labelOf = { it.labelEs },
          onSelect = { sex = it },
          chipColor = MaterialTheme.colorScheme.primaryContainer,
          chipInk = MaterialTheme.colorScheme.onPrimaryContainer,
        )

        // 5. Age & Size
        SelectorChipSection(
          title = "Edad aproximada",
          options = PetAgeGroup.entries,
          selected = ageGroup,
          labelOf = { it.labelEs },
          onSelect = { ageGroup = it },
          chipColor = MaterialTheme.colorScheme.secondaryContainer,
          chipInk = MaterialTheme.colorScheme.onSecondaryContainer,
        )

        SelectorChipSection(
          title = "Tamaño",
          options = PetSize.entries,
          selected = size,
          labelOf = { it.labelEs },
          onSelect = { size = it },
          chipColor = MaterialTheme.colorScheme.primaryContainer,
          chipInk = MaterialTheme.colorScheme.onPrimaryContainer,
        )

        // 6. Health toggles
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Salud y cuidados",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(
              selected = vaccinated,
              onClick = { vaccinated = !vaccinated },
              label = { Text("Vacunado/a") },
              leadingIcon = {
                if (vaccinated) {
                  Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                }
              },
              colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surface,
                labelColor = MaterialTheme.colorScheme.onSurface,
                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
              ),
              modifier = Modifier.testTag("adoption_vaccinated_chip"),
            )
            FilterChip(
              selected = sterilized,
              onClick = { sterilized = !sterilized },
              label = { Text("Esterilizado/a") },
              leadingIcon = {
                if (sterilized) {
                  Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                }
              },
              colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surface,
                labelColor = MaterialTheme.colorScheme.onSurface,
                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
              ),
              modifier = Modifier.testTag("adoption_sterilized_chip"),
            )
          }
        }

        if (isEditMode) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Estado de adopción",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              FilterChip(
                selected = status == "available",
                onClick = { status = "available" },
                label = { Text("Disponible") },
                colors = FilterChipDefaults.filterChipColors(
                  containerColor = MaterialTheme.colorScheme.surface,
                  labelColor = MaterialTheme.colorScheme.onSurface,
                  selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
                modifier = Modifier.testTag("edit_adoption_status_available"),
              )
              FilterChip(
                selected = status == "adopted",
                onClick = { status = "adopted" },
                label = { Text("Adoptado") },
                colors = FilterChipDefaults.filterChipColors(
                  containerColor = MaterialTheme.colorScheme.surface,
                  labelColor = MaterialTheme.colorScheme.onSurface,
                  selectedContainerColor = if (isDark) DarkLavenderContainer else LavenderPastel,
                  selectedLabelColor = if (isDark) DarkLavenderInk else LavenderDeepInk,
                ),
                modifier = Modifier.testTag("edit_adoption_status_adopted"),
              )
            }
          }
        }

        // 7. Description
        OutlinedTextField(
          value = description,
          onValueChange = { if (it.length <= 1000) description = it },
          label = { Text("Historia, personalidad y requisitos") },
          placeholder = { Text("Cuenta cómo es su carácter, si convive con niños o mascotas y qué hogar busca...") },
          minLines = 3,
          maxLines = 6,
          shape = RoundedCornerShape(16.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            focusedLabelColor = MaterialTheme.colorScheme.secondary,
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            cursorColor = MaterialTheme.colorScheme.secondary,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("adoption_description_input"),
        )

        // 8. Geographic Location Card for proximity sorting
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
                  text = if (isManualLocation) "Zona ajustada en el mapa" else "Ubicación para ordenar por cercanía",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = if (isManualLocation) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                  } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                  },
                )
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
                Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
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
                modifier = Modifier.weight(1.25f),
              ) {
                Icon(Icons.Rounded.EditLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Ajustar zona", maxLines = 1)
              }
            }
          }
        }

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
            val cleanName = petName.trim()
            val cleanDesc = description.trim()
            val resolvedPhotoBase64 = pickedImage?.base64
              ?: if (keepExistingPhoto) editingAdoption?.photoBase64?.takeIf { it.isNotBlank() } else null
            when {
              resolvedPhotoBase64 == null -> formError = "Adjunta una foto de la mascota para la galería."
              cleanName.length < 2 -> formError = "Escribe el nombre de la mascota (mínimo 2 caracteres)."
              cleanDesc.length < 5 -> formError = "Describe su historia o personalidad (mínimo 5 caracteres)."
              else -> {
                formError = null
                val targetAdoption = editingAdoption
                if (targetAdoption != null && onSaveEdit != null) {
                  onSaveEdit(
                    targetAdoption.id,
                    cleanName,
                    animalType,
                    sex,
                    ageGroup,
                    size,
                    breed.trim().takeIf { it.isNotEmpty() },
                    cleanDesc,
                    vaccinated,
                    sterilized,
                    status,
                    pinLat,
                    pinLng,
                    locationLabel,
                    isManualLocation,
                    resolvedPhotoBase64,
                  )
                } else {
                  onPublish(
                    cleanName,
                    animalType,
                    sex,
                    ageGroup,
                    size,
                    breed.trim().takeIf { it.isNotEmpty() },
                    cleanDesc,
                    vaccinated,
                    sterilized,
                    pinLat,
                    pinLng,
                    locationLabel,
                    isManualLocation,
                    resolvedPhotoBase64,
                  )
                }
              }
            }
          },
          enabled = !isPublishing && !isProcessingPhoto && !isModeratingPhoto && !isRotatingPhoto,
          shape = RoundedCornerShape(50),
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .height(54.dp)
            .testTag("submit_adoption_button"),
        ) {
          if (isPublishing) {
            CircularProgressIndicator(
              modifier = Modifier.size(22.dp),
              color = MaterialTheme.colorScheme.onSecondary,
              strokeWidth = 2.5.dp,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(if (isEditMode) "Guardando cambios..." else "Publicando en adopción...")
          } else {
            Icon(Icons.Rounded.Pets, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = when {
                isProcessingPhoto || isModeratingPhoto || isRotatingPhoto -> "Validando fotografía..."
                isEditMode -> "Guardar cambios"
                else -> "Publicar en galería de adopción"
              },
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> SelectorChipSection(
  title: String,
  options: List<T>,
  selected: T,
  labelOf: (T) -> String,
  onSelect: (T) -> Unit,
  chipColor: Color,
  chipInk: Color,
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      options.forEach { option ->
        val isSelected = selected == option
        FilterChip(
          selected = isSelected,
          onClick = { onSelect(option) },
          label = { Text(labelOf(option)) },
          colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurface,
            selectedContainerColor = chipColor,
            selectedLabelColor = chipInk,
          ),
        )
      }
    }
  }
}
