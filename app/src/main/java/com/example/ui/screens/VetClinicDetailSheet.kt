package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.VetClinic
import com.example.data.model.VetClinicDetails
import com.example.data.model.VetGoogleReview
import com.example.ui.viewmodel.UiState
import com.example.util.GeoPointData
import com.example.util.LocationHelper
import java.util.Locale

private val VetRedCrossColor = Color(0xFFD93025)
private val StarGoldColor = Color(0xFFE89B17)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VetClinicDetailSheet(
  clinic: VetClinic,
  detailState: UiState<VetClinicDetails>,
  userLocation: GeoPointData?,
  onRetry: () -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler { onDismiss() }

  val context = LocalContext.current
  val distanceLabel = remember(userLocation, clinic.latitude, clinic.longitude) {
    userLocation?.let {
      LocationHelper.formatDistance(
        LocationHelper.distanceKm(it.latitude, it.longitude, clinic.latitude, clinic.longitude)
      )
    }
  }

  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier = Modifier
      .fillMaxSize()
      .testTag("vet_clinic_detail_sheet"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
    ) {
      // Top header bar
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 10.dp, vertical = 8.dp),
      ) {
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("close_vet_detail_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Volver al mapa",
          )
        }
        Surface(
          color = Color.White,
          shape = CircleShape,
          shadowElevation = 2.dp,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.size(30.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = null,
              tint = VetRedCrossColor,
              modifier = Modifier.size(18.dp),
            )
          }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = "Clínica veterinaria",
          style = MaterialTheme.typography.titleLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (distanceLabel != null) {
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(50),
            modifier = Modifier.padding(end = 8.dp),
          ) {
            Text(
              text = distanceLabel,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
        }
      }

      when (detailState) {
        is UiState.Loading -> {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .padding(24.dp),
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              CircularProgressIndicator(color = VetRedCrossColor)
              Text(
                text = clinic.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = "Cargando detalles, dirección y reseñas de Google...",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        is UiState.Error -> {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .padding(24.dp),
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(
                text = clinic.name,
                style = MaterialTheme.typography.titleLarge,
              )
              Text(
                text = detailState.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
              )
              Button(
                onClick = onRetry,
                shape = RoundedCornerShape(50),
              ) {
                Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Reintentar")
              }
            }
          }
        }

        is UiState.Success -> {
          val details = detailState.data
          LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth(),
          ) {
            item {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                  text = details.clinic.name,
                  style = MaterialTheme.typography.headlineSmall,
                  color = MaterialTheme.colorScheme.onBackground,
                  modifier = Modifier.testTag("vet_clinic_name"),
                )

                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  if (details.rating != null) {
                    Surface(
                      color = MaterialTheme.colorScheme.tertiaryContainer,
                      shape = RoundedCornerShape(50),
                    ) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.Star,
                          contentDescription = null,
                          tint = StarGoldColor,
                          modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                          text = buildString {
                            append(String.format(Locale.getDefault(), "%.1f", details.rating))
                            if (details.userRatingCount != null) {
                              append(" (${details.userRatingCount})")
                            }
                          },
                          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                          color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                      }
                    }
                  }

                  details.openNow?.let { isOpen ->
                    Surface(
                      color = if (isOpen) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                      shape = RoundedCornerShape(50),
                    ) {
                      Text(
                        text = if (isOpen) "Abierto ahora" else "Cerrado ahora",
                        color = if (isOpen) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                      )
                    }
                  }
                }

                // Address & details card
                Surface(
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  shape = RoundedCornerShape(20.dp),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Row(verticalAlignment = Alignment.Top) {
                      Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = VetRedCrossColor,
                        modifier = Modifier
                          .padding(top = 2.dp)
                          .size(18.dp),
                      )
                      Spacer(modifier = Modifier.width(8.dp))
                      Column {
                        Text(
                          text = "Dirección",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                          text = details.formattedAddress,
                          style = MaterialTheme.typography.bodyMedium,
                          color = MaterialTheme.colorScheme.onBackground,
                          modifier = Modifier.testTag("vet_clinic_address"),
                        )
                      }
                    }

                    if (!details.editorialSummary.isNullOrBlank()) {
                      Text(
                        text = details.editorialSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }

                    if (details.weekdayHours.isNotEmpty()) {
                      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                      Row(verticalAlignment = Alignment.Top) {
                        Icon(
                          imageVector = Icons.Rounded.Schedule,
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.secondary,
                          modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                          Text(
                            text = "Horarios",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                          details.weekdayHours.forEach { dayLine ->
                            Text(
                              text = dayLine,
                              style = MaterialTheme.typography.bodySmall,
                              color = MaterialTheme.colorScheme.onBackground,
                            )
                          }
                        }
                      }
                    }
                  }
                }

                // Action buttons row (Call, Google Maps, Website)
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  if (!details.phoneNumber.isNullOrBlank()) {
                    Button(
                      onClick = { openDialer(context, details.phoneNumber) },
                      shape = RoundedCornerShape(50),
                      colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                      ),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Phone,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(details.phoneNumber)
                    }
                  }

                  val mapsUrl = details.googleMapsUri
                  if (!mapsUrl.isNullOrBlank()) {
                    OutlinedButton(
                      onClick = { openSafeWebUrl(context, mapsUrl) },
                      shape = RoundedCornerShape(50),
                      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Directions,
                        contentDescription = null,
                        tint = VetRedCrossColor,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Abrir en Google Maps")
                    }
                  }

                  if (!details.websiteUri.isNullOrBlank()) {
                    OutlinedButton(
                      onClick = { openSafeWebUrl(context, details.websiteUri) },
                      shape = RoundedCornerShape(50),
                      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Sitio web")
                    }
                  }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                  text = if (details.reviews.isNotEmpty()) {
                    "Reseñas de Google (${details.reviews.size})"
                  } else {
                    "Reseñas de Google"
                  },
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onBackground,
                )
              }
            }

            if (details.reviews.isEmpty()) {
              item {
                Surface(
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  shape = RoundedCornerShape(18.dp),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Text(
                      text = details.reviewsStatusMessage
                        ?: "No hay reseñas de Google disponibles para mostrar.",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!details.googleMapsUri.isNullOrBlank()) {
                      OutlinedButton(
                        onClick = { openSafeWebUrl(context, details.googleMapsUri) },
                        shape = RoundedCornerShape(50),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.Star,
                          contentDescription = null,
                          tint = StarGoldColor,
                          modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ver reseñas en Google Maps")
                      }
                    }
                  }
                }
              }
            } else {
              items(details.reviews) { review ->
                VetReviewCard(review = review)
              }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
          }
        }
      }
    }
  }
}

@Composable
private fun VetReviewCard(review: VetGoogleReview) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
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
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (!review.authorPhotoUrl.isNullOrBlank()) {
          AsyncImage(
            model = review.authorPhotoUrl,
            contentDescription = review.authorName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(36.dp)
              .clip(CircleShape),
          )
        } else {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(36.dp)
              .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
          ) {
            Text(
              text = review.authorName.take(1).uppercase(),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
          }
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = review.authorName,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            repeat(5) { idx ->
              Icon(
                imageVector = if (idx < review.rating) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = null,
                tint = StarGoldColor,
                modifier = Modifier.size(14.dp),
              )
            }
            if (review.relativeTime.isNotBlank()) {
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = review.relativeTime,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      if (review.text.isNotBlank()) {
        Text(
          text = review.text,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
      }
    }
  }
}

private fun openDialer(context: Context, phone: String) {
  runCatching {
    val clean = phone.trim()
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(clean)}"))
    context.startActivity(intent)
  }
}

private fun openSafeWebUrl(context: Context, rawUrl: String) {
  runCatching {
    val parsed = Uri.parse(rawUrl.trim())
    val scheme = parsed.scheme?.lowercase(Locale.ROOT)
    if (scheme == "https" || scheme == "http" || scheme == "geo") {
      val intent = Intent(Intent.ACTION_VIEW, parsed)
      context.startActivity(intent)
    }
  }
}
