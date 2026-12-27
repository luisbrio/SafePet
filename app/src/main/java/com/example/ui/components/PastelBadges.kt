package com.example.ui.components

import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AnimalType
import com.example.data.model.PetPost
import com.example.data.model.PostCategory
import com.example.data.model.ReportReason
import com.example.ui.theme.DarkHoneyTertiary
import com.example.ui.theme.DarkLavenderContainer
import com.example.ui.theme.DarkLavenderInk
import com.example.ui.theme.DarkMintSecondary
import com.example.ui.theme.DarkRoseAbuse
import com.example.ui.theme.DarkSkyContainer
import com.example.ui.theme.DarkSkyInk
import com.example.ui.theme.HoneyDeepInk
import com.example.ui.theme.HoneyPastelContainer
import com.example.ui.theme.HoneyTertiary
import com.example.ui.theme.LavenderDeepInk
import com.example.ui.theme.LavenderPastel
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MintDeepInk
import com.example.ui.theme.MintPastelContainer
import com.example.ui.theme.MintSecondary
import com.example.ui.theme.RoseAbuse
import com.example.ui.theme.RoseDeepInk
import com.example.ui.theme.RosePastelContainer
import com.example.ui.theme.SkyDeepInk
import com.example.ui.theme.SkyPastel
import com.example.util.MediaHelper
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

data class CategoryVisualStyle(
  val containerColor: Color,
  val contentColor: Color,
  val pinColorInt: Int,
  val pinStrokeColorInt: Int,
  val label: String,
  val icon: ImageVector,
)

fun categoryStyle(
  category: PostCategory,
  isResolved: Boolean = false,
  darkTheme: Boolean = false,
): CategoryVisualStyle {
  if (isResolved) {
    return CategoryVisualStyle(
      containerColor = if (darkTheme) DarkLavenderContainer else LavenderPastel,
      contentColor = if (darkTheme) DarkLavenderInk else LavenderDeepInk,
      pinColorInt = 0xFF8A74B8.toInt(),
      pinStrokeColorInt = 0xFFFFFFFF.toInt(),
      label = "Resuelto",
      icon = Icons.Rounded.CheckCircle,
    )
  }
  return when (category) {
    PostCategory.LOST -> CategoryVisualStyle(
      containerColor = if (darkTheme) HoneyDeepInk else HoneyPastelContainer,
      contentColor = if (darkTheme) HoneyPastelContainer else HoneyDeepInk,
      pinColorInt = 0xFFE3A12B.toInt(),
      pinStrokeColorInt = 0xFFFFFFFF.toInt(),
      label = "Mascota perdida",
      icon = Icons.Rounded.Search,
    )
    PostCategory.FOUND -> CategoryVisualStyle(
      containerColor = if (darkTheme) MintDeepInk else MintPastelContainer,
      contentColor = if (darkTheme) MintPastelContainer else MintDeepInk,
      pinColorInt = 0xFF3E9C83.toInt(),
      pinStrokeColorInt = 0xFFFFFFFF.toInt(),
      label = "Mascota encontrada",
      icon = Icons.Rounded.Favorite,
    )
    PostCategory.ABUSE -> CategoryVisualStyle(
      containerColor = if (darkTheme) RoseDeepInk else RosePastelContainer,
      contentColor = if (darkTheme) RosePastelContainer else RoseDeepInk,
      pinColorInt = 0xFFC74A7E.toInt(),
      pinStrokeColorInt = 0xFFFFFFFF.toInt(),
      label = "Maltrato animal",
      icon = Icons.Rounded.ReportProblem,
    )
  }
}

@Composable
fun CategoryPill(
  category: PostCategory,
  isResolved: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val style = categoryStyle(category, isResolved, darkTheme = LocalIsDarkTheme.current)
  Surface(
    color = style.containerColor,
    shape = RoundedCornerShape(50),
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
      Icon(
        imageVector = style.icon,
        contentDescription = null,
        tint = style.contentColor,
        modifier = Modifier.size(14.dp),
      )
      Spacer(modifier = Modifier.width(5.dp))
      Text(
        text = style.label,
        color = style.contentColor,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
      )
    }
  }
}

@Composable
fun AnimalTypePill(
  animalType: AnimalType,
  modifier: Modifier = Modifier,
) {
  val isDark = LocalIsDarkTheme.current
  val container = if (isDark) DarkSkyContainer else SkyPastel
  val content = if (isDark) DarkSkyInk else SkyDeepInk
  Surface(
    color = container,
    shape = RoundedCornerShape(50),
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Pets,
        contentDescription = null,
        tint = content,
        modifier = Modifier.size(13.dp),
      )
      Spacer(modifier = Modifier.width(4.dp))
      Text(
        text = animalType.labelEs,
        color = content,
        style = MaterialTheme.typography.labelMedium,
      )
    }
  }
}

fun formatRelativeTime(timestamp: Timestamp?): String {
  if (timestamp == null) return "Recién publicado"
  val diffMs = (System.currentTimeMillis() - timestamp.toDate().time).coerceAtLeast(0L)
  val mins = TimeUnit.MILLISECONDS.toMinutes(diffMs)
  val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
  val days = TimeUnit.MILLISECONDS.toDays(diffMs)
  return when {
    mins < 1 -> "Ahora mismo"
    mins < 60 -> "Hace $mins min"
    hours < 24 -> "Hace $hours h"
    days == 1L -> "Ayer"
    else -> "Hace $days días"
  }
}

@Composable
fun PostMediaThumbnail(
  post: PetPost,
  modifier: Modifier = Modifier,
) {
  val base64ToDecode = when (post.mediaType) {
    "image" -> post.mediaBase64
    "video" -> post.thumbnailBase64
    else -> null
  }
  val isBlurred = post.shouldBlurMedia
  val bitmap by produceState<Bitmap?>(initialValue = null, base64ToDecode, isBlurred) {
    value = withContext(Dispatchers.Default) {
      val decoded = MediaHelper.decodeBase64Bitmap(base64ToDecode) ?: return@withContext null
      if (isBlurred) MediaHelper.createBlurredPreviewBitmap(decoded) else decoded
    }
  }

  if (bitmap != null) {
    val imageBlurModifier = if (isBlurred && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      Modifier.fillMaxSize().blur(18.dp)
    } else {
      Modifier.fillMaxSize()
    }
    Box(modifier = modifier.clip(RoundedCornerShape(16.dp))) {
      Image(
        bitmap = bitmap!!.asImageBitmap(),
        contentDescription = post.title,
        contentScale = ContentScale.Crop,
        modifier = imageBlurModifier,
      )
      if (isBlurred) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .testTag("blurred_post_thumbnail_${post.id}"),
        ) {
          Icon(
            imageVector = Icons.Rounded.VisibilityOff,
            contentDescription = "Imagen difuminada por denuncia",
            tint = Color.White,
            modifier = Modifier.size(22.dp),
          )
        }
      } else if (post.mediaType == "video") {
        Surface(
          color = Color.Black.copy(alpha = 0.55f),
          shape = CircleShape,
          modifier = Modifier
            .align(Alignment.Center)
            .size(34.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.PlayArrow,
              contentDescription = "Video",
              tint = Color.White,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }
  } else {
    val style = categoryStyle(post.postCategory, post.isResolved, darkTheme = LocalIsDarkTheme.current)
    Box(
      contentAlignment = Alignment.Center,
      modifier = modifier
        .clip(RoundedCornerShape(16.dp))
        .background(style.containerColor),
    ) {
      Icon(
        imageVector = Icons.Rounded.Pets,
        contentDescription = null,
        tint = style.contentColor.copy(alpha = 0.7f),
        modifier = Modifier.size(28.dp),
      )
    }
  }
}

@Composable
fun PostMediaViewer(
  post: PetPost,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val isBlurred = post.shouldBlurMedia
  val imageBase64 = if (post.mediaType == "image") post.mediaBase64 else post.thumbnailBase64
  val previewBitmap by produceState<Bitmap?>(initialValue = null, imageBase64, isBlurred) {
    value = withContext(Dispatchers.Default) {
      val decoded = MediaHelper.decodeBase64Bitmap(imageBase64) ?: return@withContext null
      if (isBlurred) MediaHelper.createBlurredPreviewBitmap(decoded) else decoded
    }
  }

  var showZoomDialog by remember { mutableStateOf(false) }
  var isPlayingVideo by remember(post.id) { mutableStateOf(false) }

  if (post.mediaType == "none" || previewBitmap == null) return

  if (!isBlurred && post.mediaType == "video" && !post.mediaBase64.isNullOrBlank() && isPlayingVideo) {
    val videoFile by produceState<java.io.File?>(initialValue = null, post.id, post.mediaBase64) {
      value = withContext(Dispatchers.IO) {
        MediaHelper.writeTempVideoFile(context, post.id, post.mediaBase64)
      }
    }
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = Color.Black,
      modifier = modifier
        .fillMaxWidth()
        .height(230.dp),
    ) {
      if (videoFile != null) {
        AndroidView(
          factory = { ctx ->
            VideoView(ctx).apply {
              val controller = MediaController(ctx)
              controller.setAnchorView(this)
              setMediaController(controller)
              setVideoURI(Uri.fromFile(videoFile))
              setOnPreparedListener { mp ->
                mp.isLooping = true
                start()
              }
            }
          },
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
    return
  }

  val viewerImageModifier = if (isBlurred && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    Modifier.fillMaxSize().blur(24.dp)
  } else {
    Modifier.fillMaxSize()
  }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(220.dp)
      .clip(RoundedCornerShape(20.dp))
      .clickable(enabled = !isBlurred) {
        if (post.mediaType == "video" && !post.mediaBase64.isNullOrBlank()) {
          isPlayingVideo = true
        } else {
          showZoomDialog = true
        }
      },
  ) {
    Image(
      bitmap = previewBitmap!!.asImageBitmap(),
      contentDescription = "Foto o captura adjunta de ${post.title}",
      contentScale = ContentScale.Crop,
      modifier = viewerImageModifier,
    )

    if (isBlurred) {
      ModeratedBlurOverlay(
        reportCount = post.reportCount,
        modifier = Modifier
          .fillMaxSize()
          .testTag("blurred_post_viewer_${post.id}"),
      )
    } else if (post.mediaType == "video") {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.25f)),
        contentAlignment = Alignment.Center,
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = CircleShape,
            shadowElevation = 4.dp,
            modifier = Modifier.size(56.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = if (!post.mediaBase64.isNullOrBlank()) Icons.Rounded.PlayArrow else Icons.Rounded.Videocam,
                contentDescription = "Reproducir video corto",
                tint = Color.White,
                modifier = Modifier.size(30.dp),
              )
            }
          }
          Spacer(modifier = Modifier.height(6.dp))
          Surface(
            color = Color.Black.copy(alpha = 0.6f),
            shape = RoundedCornerShape(50),
          ) {
            Text(
              text = if (!post.mediaBase64.isNullOrBlank()) "Tocar para reproducir video" else "Captura de video adjunto",
              color = Color.White,
              style = MaterialTheme.typography.labelSmall,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }
      }
    }
  }

  if (showZoomDialog && !isBlurred && previewBitmap != null) {
    Dialog(
      onDismissRequest = { showZoomDialog = false },
      properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.9f))
          .clickable { showZoomDialog = false },
      ) {
        Image(
          bitmap = previewBitmap!!.asImageBitmap(),
          contentDescription = post.title,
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
            contentDescription = "Cerrar imagen",
            tint = Color.White,
          )
        }
      }
    }
  }
}

@Composable
fun ModeratedBlurOverlay(
  reportCount: Long,
  compact: Boolean = false,
  modifier: Modifier = Modifier,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier.background(Color.Black.copy(alpha = 0.45f)),
  ) {
    if (compact) {
      Surface(
        color = Color.Black.copy(alpha = 0.68f),
        shape = RoundedCornerShape(50),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.VisibilityOff,
            contentDescription = "Imagen difuminada por denuncia",
            tint = Color.White,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = "Difuminada",
            color = Color.White,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
          )
        }
      }
    } else {
      Surface(
        color = Color.Black.copy(alpha = 0.72f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.padding(horizontal = 18.dp),
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.VisibilityOff,
            contentDescription = "Imagen difuminada por denuncia",
            tint = Color.White,
            modifier = Modifier.size(26.dp),
          )
          Text(
            text = "Imagen difuminada por denuncia",
            color = Color.White,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
          )
          Text(
            text = if (reportCount == 1L) {
              "Recibió 1 denuncia de la comunidad (más de 5 la ocultarán)."
            } else {
              "Recibió $reportCount denuncias de la comunidad (más de 5 la ocultarán)."
            },
            color = Color.White.copy(alpha = 0.86f),
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
          )
        }
      }
    }
  }
}

@Composable
fun ReportPostDialog(
  titleText: String = "Denunciar publicación",
  onDismiss: () -> Unit,
  onSubmit: (ReportReason, String?) -> Unit,
) {
  var selectedReason by remember { mutableStateOf(ReportReason.INAPPROPRIATE_CONTENT) }
  var details by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = titleText,
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Cuéntanos por qué esta publicación contiene material inapropiado, engañoso o fraudulento:",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ReportReason.entries.forEach { reason ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .clickable { selectedReason = reason }
              .padding(vertical = 2.dp),
          ) {
            RadioButton(
              selected = selectedReason == reason,
              onClick = { selectedReason = reason },
            )
            Text(
              text = reason.labelEs,
              style = MaterialTheme.typography.bodyMedium,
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
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSubmit(selectedReason, details.takeIf { it.isNotBlank() }) },
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.testTag("confirm_report_button"),
      ) {
        Text("Enviar denuncia")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancelar")
      }
    },
  )
}

fun categoryMarkerAccentColor(
  category: PostCategory,
  isResolved: Boolean,
  darkTheme: Boolean = false,
): Color {
  if (isResolved) return if (darkTheme) DarkLavenderInk else LavenderDeepInk
  return when (category) {
    PostCategory.LOST -> if (darkTheme) DarkHoneyTertiary else HoneyTertiary
    PostCategory.FOUND -> if (darkTheme) DarkMintSecondary else MintSecondary
    PostCategory.ABUSE -> if (darkTheme) DarkRoseAbuse else RoseAbuse
  }
}
