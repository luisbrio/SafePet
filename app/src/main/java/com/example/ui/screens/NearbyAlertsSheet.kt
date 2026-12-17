package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PetPost
import com.example.ui.components.CategoryPill
import com.example.ui.components.PostMediaThumbnail
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.CreamCanvas
import com.example.ui.theme.HoneyDeepInk
import com.example.ui.theme.HoneyPastelContainer
import com.example.ui.theme.MintDeepInk
import com.example.ui.theme.MintPastelContainer
import com.example.ui.theme.SoftClayOutline
import com.example.ui.theme.WarmBlushSurface
import com.example.util.GeoPointData
import com.example.util.LocationHelper
import com.example.util.NearbyNotificationManager
import kotlin.math.roundToInt

@Composable
fun NearbyAlertsSheet(
  posts: List<PetPost>,
  userLocation: GeoPointData?,
  notificationsEnabled: Boolean,
  radiusKm: Int,
  onToggleNotifications: (Boolean, Int) -> Unit,
  onRequestNotificationPermission: () -> Unit,
  onSelectPost: (PetPost) -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler { onDismiss() }

  val context = LocalContext.current
  val hasSystemNotifPerm = NearbyNotificationManager.hasNotificationPermission(context)

  var enabledState by remember(notificationsEnabled) { mutableStateOf(notificationsEnabled) }
  var radiusSlider by remember(radiusKm) { mutableFloatStateOf(radiusKm.toFloat()) }

  val nearbyPosts = remember(posts, userLocation, radiusSlider) {
    val active = posts.filter { it.status == "active" }
    if (userLocation == null) {
      active.map { it to null as Double? }
    } else {
      active
        .map { post ->
          post to LocationHelper.distanceKm(
            userLocation.latitude,
            userLocation.longitude,
            post.latitude,
            post.longitude,
          )
        }
        .filter { (_, dist) -> dist <= radiusSlider.roundToInt() }
        .sortedBy { (_, dist) -> dist }
    }
  }

  Surface(
    color = CreamCanvas,
    modifier = Modifier.fillMaxSize(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 10.dp, vertical = 8.dp),
      ) {
        IconButton(onClick = onDismiss) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Volver",
          )
        }
        Text(
          text = "Alertas cercanas",
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.weight(1f),
        )
      }

      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Surface(
            color = WarmBlushSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, SoftClayOutline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(
                  imageVector = if (enabledState) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Notificaciones de zona",
                    style = MaterialTheme.typography.titleMedium,
                  )
                  Text(
                    text = "Te avisamos cuando alguien cercano publique algo nuevo",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Switch(
                  checked = enabledState,
                  onCheckedChange = { checked ->
                    enabledState = checked
                    onToggleNotifications(checked, radiusSlider.roundToInt())
                  },
                )
              }

              if (!hasSystemNotifPerm) {
                Surface(
                  color = HoneyPastelContainer,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp),
                  ) {
                    Text(
                      text = "Activa el permiso de notificaciones para recibir avisos del sistema.",
                      style = MaterialTheme.typography.bodySmall,
                      color = HoneyDeepInk,
                      modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                      onClick = onRequestNotificationPermission,
                      colors = ButtonDefaults.buttonColors(
                        containerColor = HoneyDeepInk,
                        contentColor = Color.White,
                      ),
                      shape = RoundedCornerShape(50),
                    ) {
                      Text("Activar", style = MaterialTheme.typography.labelSmall)
                    }
                  }
                }
              }

              Column {
                Row(
                  horizontalArrangement = Arrangement.SpaceBetween,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = "Radio de búsqueda y alertas",
                    style = MaterialTheme.typography.labelLarge,
                  )
                  Text(
                    text = "${radiusSlider.roundToInt()} km",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                Slider(
                  value = radiusSlider,
                  onValueChange = { radiusSlider = it },
                  onValueChangeFinished = {
                    onToggleNotifications(enabledState, radiusSlider.roundToInt())
                  },
                  valueRange = 1f..50f,
                  steps = 48,
                )
              }
            }
          }
        }

        item {
          Text(
            text = "Reportes cerca de ti (${nearbyPosts.size})",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 4.dp),
          )
        }

        if (nearbyPosts.isEmpty()) {
          item {
            Surface(
              color = MintPastelContainer.copy(alpha = 0.55f),
              shape = RoundedCornerShape(20.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = if (userLocation == null) {
                  "Activa tu ubicación GPS en el mapa para calcular la distancia a los reportes cercanos."
                } else {
                  "No hay reportes activos dentro de ${radiusSlider.roundToInt()} km en este momento."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MintDeepInk,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else {
          items(nearbyPosts, key = { it.first.id }) { (post, distKm) ->
            Surface(
              color = Color.White,
              shape = RoundedCornerShape(20.dp),
              border = BorderStroke(1.dp, SoftClayOutline),
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelectPost(post) },
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(12.dp),
              ) {
                PostMediaThumbnail(
                  post = post,
                  modifier = Modifier.size(64.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    CategoryPill(category = post.postCategory)
                    if (distKm != null) {
                      Text(
                        text = LocationHelper.formatDistance(distKm),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                      )
                    }
                  }
                  Text(
                    text = post.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${post.locationLabel.ifBlank { "En el mapa" }} • ${formatRelativeTime(post.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
      }
    }
  }
}
