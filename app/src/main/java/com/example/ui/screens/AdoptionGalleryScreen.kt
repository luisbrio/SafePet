package com.example.ui.screens

import android.graphics.Bitmap
import android.os.Build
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdoptionAnimalType
import com.example.data.model.AdoptionFilterState
import com.example.data.model.AdoptionPost
import com.example.data.model.PetAgeGroup
import com.example.data.model.PetSex
import com.example.data.model.PetSize
import com.example.ui.components.ModeratedBlurOverlay
import com.example.ui.components.formatRelativeTime
import androidx.compose.material3.ButtonDefaults
import com.example.ui.theme.DarkLavenderContainer
import com.example.ui.theme.DarkLavenderInk
import com.example.ui.theme.DarkSkyContainer
import com.example.ui.theme.DarkSkyInk
import com.example.ui.theme.LavenderDeepInk
import com.example.ui.theme.LavenderPastel
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.SkyDeepInk
import com.example.ui.theme.SkyPastel
import com.example.ui.viewmodel.AdoptionUiState
import com.example.ui.viewmodel.UiState
import com.example.util.LocationHelper
import com.example.util.MediaHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdoptionGalleryScreen(
  uiState: AdoptionUiState,
  currentUserId: String,
  onSelectAnimalType: (AdoptionAnimalType?) -> Unit,
  onUpdateFilters: ((AdoptionFilterState) -> AdoptionFilterState) -> Unit,
  onResetFilters: () -> Unit,
  onToggleLayout: () -> Unit,
  onOpenAdoptionDetail: (AdoptionPost) -> Unit,
  onStartPrivateChat: (AdoptionPost) -> Unit,
  onPublishAdoptionClick: () -> Unit,
  modifier: Modifier = Modifier,
  chatsCount: Int = 0,
  onOpenMessages: (() -> Unit)? = null,
  onUserClick: (userId: String, userName: String) -> Unit = { _, _ -> },
  topHeaderSpacerHeight: Dp = 0.dp,
  showPublishFab: Boolean = true,
) {
  var showFiltersSheet by remember { mutableStateOf(false) }
  val visibleAdoptions = uiState.filteredAdoptions
  val secondaryFilterCount = uiState.filters.activeSecondaryFilterCount
  val totalFilterCount = uiState.filters.activeTotalFilterCount

  val isDark = LocalIsDarkTheme.current
  val lavenderBg = if (isDark) DarkLavenderContainer else LavenderPastel
  val lavenderInk = if (isDark) DarkLavenderInk else LavenderDeepInk

  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier = modifier.fillMaxSize(),
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .statusBarsPadding(),
      ) {
        if (topHeaderSpacerHeight > 0.dp) {
          Spacer(modifier = Modifier.height(topHeaderSpacerHeight))
        }
        // Header pill + quick Instagram gallery actions
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(26.dp),
          shadowElevation = 4.dp,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .align(Alignment.CenterHorizontally),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          ) {
            Surface(
              color = MaterialTheme.colorScheme.secondaryContainer,
              shape = CircleShape,
              modifier = Modifier.size(40.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.VolunteerActivism,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.size(21.dp),
                )
              }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Adopción responsable",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = if (uiState.userLocation != null) {
                  "${visibleAdoptions.size} mascotas • Por cercanía"
                } else {
                  "${visibleAdoptions.size} mascotas en adopción"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            IconButton(
              onClick = onToggleLayout,
              modifier = Modifier.testTag("toggle_adoption_layout_button"),
            ) {
              Icon(
                imageVector = if (uiState.isFeedLayout) Icons.Rounded.GridView else Icons.Rounded.ViewAgenda,
                contentDescription = if (uiState.isFeedLayout) "Ver cuadrícula" else "Ver galería ampliada",
                tint = MaterialTheme.colorScheme.onBackground,
              )
            }

            if (onOpenMessages != null) {
              IconButton(
                onClick = onOpenMessages,
                modifier = Modifier.testTag("open_adoption_messages_button"),
              ) {
                BadgedBox(
                  badge = {
                    if (chatsCount > 0) {
                      Badge(containerColor = MaterialTheme.colorScheme.secondary) {
                        Text(chatsCount.coerceAtMost(99).toString())
                      }
                    }
                  }
                ) {
                  Icon(
                    imageVector = Icons.Rounded.MailOutline,
                    contentDescription = "Mensajes privados de adopción",
                    tint = MaterialTheme.colorScheme.onBackground,
                  )
                }
              }
            }

            IconButton(
              onClick = { showFiltersSheet = true },
              modifier = Modifier.testTag("open_adoption_filters_button"),
            ) {
              BadgedBox(
                badge = {
                  if (totalFilterCount > 0) {
                    Badge(containerColor = MaterialTheme.colorScheme.primary) {
                      Text(totalFilterCount.toString())
                    }
                  }
                }
              ) {
                Icon(
                  imageVector = Icons.Rounded.FilterList,
                  contentDescription = "Filtros de adopción",
                  tint = MaterialTheme.colorScheme.onBackground,
                )
              }
            }
          }
        }

        // Quick species & attribute filter bar
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 2.dp),
        ) {
          FilterChip(
            selected = uiState.filters.animalType == null,
            onClick = { onSelectAnimalType(null) },
            label = { Text("Todos") },
            colors = FilterChipDefaults.filterChipColors(
              containerColor = MaterialTheme.colorScheme.surface,
              labelColor = MaterialTheme.colorScheme.onSurface,
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            modifier = Modifier.testTag("adoption_filter_all"),
          )

          AdoptionAnimalType.entries.forEach { animal ->
            val selected = uiState.filters.animalType == animal
            val labelPlural = when (animal) {
              AdoptionAnimalType.DOG -> "Perros"
              AdoptionAnimalType.CAT -> "Gatos"
              AdoptionAnimalType.OTHER -> "Otros"
            }
            FilterChip(
              selected = selected,
              onClick = { onSelectAnimalType(if (selected) null else animal) },
              label = { Text(labelPlural) },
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
                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
              ),
              modifier = Modifier.testTag("adoption_filter_${animal.key}"),
            )
          }

          FilterChip(
            selected = secondaryFilterCount > 0,
            onClick = { showFiltersSheet = true },
            label = {
              Text(
                if (secondaryFilterCount > 0) "Más filtros ($secondaryFilterCount)"
                else "Sexo, edad, tamaño"
              )
            },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.FilterList,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              containerColor = MaterialTheme.colorScheme.surface,
              labelColor = MaterialTheme.colorScheme.onSurface,
              iconColor = MaterialTheme.colorScheme.onSurface,
              selectedContainerColor = lavenderBg,
              selectedLabelColor = lavenderInk,
              selectedLeadingIconColor = lavenderInk,
            ),
            modifier = Modifier.testTag("adoption_secondary_filters_chip"),
          )
        }

        // Gallery body
        when (val state = uiState.adoptionsState) {
          is UiState.Loading -> {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            ) {
              CircularProgressIndicator()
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
              Text(
                text = state.message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
              )
            }
          }
          is UiState.Success -> {
            if (visibleAdoptions.isEmpty()) {
              AdoptionEmptyState(
                hasFilters = uiState.filters != AdoptionFilterState(),
                onResetFilters = onResetFilters,
                onPublishClick = onPublishAdoptionClick,
                modifier = Modifier
                  .weight(1f)
                  .fillMaxWidth(),
              )
            } else if (uiState.isFeedLayout) {
              LazyColumn(
                contentPadding = PaddingValues(
                  top = 10.dp,
                  bottom = 112.dp,
                  start = 16.dp,
                  end = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                  .weight(1f)
                  .fillMaxWidth()
                  .testTag("adoption_feed_list"),
              ) {
                items(visibleAdoptions, key = { it.id }) { adoption ->
                  val distanceLabel = uiState.distanceKmFor(adoption)?.let { LocationHelper.formatDistance(it) }
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    AdoptionInstagramFeedCard(
                      adoption = adoption,
                      distanceLabel = distanceLabel,
                      isOwnPost = adoption.authorId == currentUserId,
                      onOpenDetail = { onOpenAdoptionDetail(adoption) },
                      onStartChat = { onStartPrivateChat(adoption) },
                      onAuthorClick = { onUserClick(adoption.authorId, adoption.authorName) },
                      modifier = Modifier.widthIn(max = 560.dp),
                    )
                  }
                }
              }
            } else {
              LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 164.dp),
                contentPadding = PaddingValues(
                  top = 10.dp,
                  bottom = 112.dp,
                  start = 16.dp,
                  end = 16.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                  .weight(1f)
                  .fillMaxWidth()
                  .testTag("adoption_photo_grid"),
              ) {
                items(visibleAdoptions, key = { it.id }) { adoption ->
                  val distanceLabel = uiState.distanceKmFor(adoption)?.let { LocationHelper.formatDistance(it) }
                  AdoptionGridCard(
                    adoption = adoption,
                    distanceLabel = distanceLabel,
                    onClick = { onOpenAdoptionDetail(adoption) },
                  )
                }
              }
            }
          }
        }
      }

      if (showPublishFab) {
        // Primary Publish Adoption FAB
        ExtendedFloatingActionButton(
          onClick = onPublishAdoptionClick,
          icon = {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = null,
            )
          },
          text = { Text("Dar en adopción", style = MaterialTheme.typography.labelLarge) },
          containerColor = MaterialTheme.colorScheme.secondary,
          contentColor = MaterialTheme.colorScheme.onSecondary,
          shape = RoundedCornerShape(50),
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 16.dp, bottom = 16.dp)
            .testTag("publish_adoption_fab"),
        )
      }
    }
  }

  if (showFiltersSheet) {
    AdoptionFiltersBottomSheet(
      currentFilters = uiState.filters,
      onUpdateFilters = onUpdateFilters,
      onReset = onResetFilters,
      onDismiss = { showFiltersSheet = false },
    )
  }
}

@Composable
private fun AdoptionGridCard(
  adoption: AdoptionPost,
  distanceLabel: String?,
  onClick: () -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  val lavenderBg = if (isDark) DarkLavenderContainer else LavenderPastel
  val lavenderInk = if (isDark) DarkLavenderInk else LavenderDeepInk

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(22.dp),
    shadowElevation = 2.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onClick() }
      .testTag("adoption_card_${adoption.id}"),
  ) {
    Column {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(1f)
          .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)),
      ) {
        AdoptionPhotoImage(
          photoBase64 = adoption.photoBase64,
          contentDescription = "Foto de ${adoption.petName}",
          blurred = adoption.shouldBlurMedia,
          reportCount = adoption.reportCount,
          compactBlurOverlay = true,
          modifier = Modifier.fillMaxSize(),
        )

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .align(Alignment.BottomCenter)
            .background(
              Brush.verticalGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.58f))
              )
            ),
        )

        if (distanceLabel != null) {
          Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            shape = RoundedCornerShape(50),
            modifier = Modifier
              .align(Alignment.TopStart)
              .padding(8.dp),
          ) {
            Text(
              text = distanceLabel,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onBackground,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }

        Surface(
          color = if (adoption.adopted) lavenderBg else MaterialTheme.colorScheme.secondaryContainer,
          shape = RoundedCornerShape(50),
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(8.dp),
        ) {
          Text(
            text = if (adoption.adopted) "Adoptado" else adoption.animalKind.labelEs,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (adoption.adopted) lavenderInk else MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
          Text(
            text = adoption.petName,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          if (adoption.commentCount > 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Rounded.ChatBubbleOutline,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(13.dp),
              )
              Spacer(modifier = Modifier.width(3.dp))
              Text(
                text = adoption.commentCount.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
              )
            }
          }
        }
      }

      Column(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text(
          text = "${adoption.petSex.labelEs} • ${adoption.petAgeGroup.labelEs}",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "Tamaño ${adoption.petSize.labelEs.lowercase()}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun AdoptionInstagramFeedCard(
  adoption: AdoptionPost,
  distanceLabel: String?,
  isOwnPost: Boolean,
  onOpenDetail: () -> Unit,
  onStartChat: () -> Unit,
  onAuthorClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isDark = LocalIsDarkTheme.current
  val lavenderBg = if (isDark) DarkLavenderContainer else LavenderPastel
  val lavenderInk = if (isDark) DarkLavenderInk else LavenderDeepInk
  val skyBg = if (isDark) DarkSkyContainer else SkyPastel
  val skyInk = if (isDark) DarkSkyInk else SkyDeepInk

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(24.dp),
    shadowElevation = 2.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier
      .fillMaxWidth()
      .clickable { onOpenDetail() },
  ) {
    Column {
      // Instagram-style author header (clickable to open user quick profile popup)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 10.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onAuthorClick() }
            .padding(vertical = 2.dp)
            .testTag("adoption_feed_author_${adoption.id}"),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(38.dp)
              .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
          ) {
            Text(
              text = adoption.authorName.take(1).uppercase(),
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = adoption.authorName,
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = buildString {
                append(adoption.locationLabel.ifBlank { "Cerca de ti" })
                append(" • ${formatRelativeTime(adoption.createdAt)}")
              },
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        if (distanceLabel != null) {
          Surface(
            color = skyBg,
            shape = RoundedCornerShape(50),
          ) {
            Text(
              text = distanceLabel,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = skyInk,
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            )
          }
        }
      }

      // Square photo
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(1.05f),
      ) {
        AdoptionPhotoImage(
          photoBase64 = adoption.photoBase64,
          contentDescription = "Foto de ${adoption.petName}",
          blurred = adoption.shouldBlurMedia,
          reportCount = adoption.reportCount,
          compactBlurOverlay = false,
          modifier = Modifier.fillMaxSize(),
        )
        if (adoption.adopted) {
          Surface(
            color = lavenderBg,
            shape = RoundedCornerShape(50),
            modifier = Modifier
              .align(Alignment.TopEnd)
              .padding(12.dp),
          ) {
            Text(
              text = "Adoptado",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = lavenderInk,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
          }
        }
      }

      // Action bar & details
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          OutlinedButton(
            onClick = onOpenDetail,
            shape = RoundedCornerShape(50),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.ChatBubbleOutline,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Comentarios (${adoption.commentCount})")
          }

          if (!isOwnPost && !adoption.adopted) {
            Button(
              onClick = onStartChat,
              shape = RoundedCornerShape(50),
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Send,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("Mensaje privado", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = adoption.petName,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          )
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(50),
          ) {
            Text(
              text = "${adoption.animalKind.labelEs} • ${adoption.petSex.labelEs} • ${adoption.petAgeGroup.labelEs} • ${adoption.petSize.labelEs}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            )
          }
        }

        Text(
          text = adoption.description,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun AdoptionEmptyState(
  hasFilters: Boolean,
  onResetFilters: () -> Unit,
  onPublishClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier = modifier.padding(32.dp),
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_empty_pets),
      contentDescription = "Sin mascotas en adopción con estos filtros",
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .size(200.dp)
        .clip(RoundedCornerShape(28.dp)),
    )
    Spacer(modifier = Modifier.height(16.dp))
    Text(
      text = if (hasFilters) "Ninguna mascota coincide con esos filtros" else "Aún no hay animalitos en adopción",
      style = MaterialTheme.typography.titleLarge,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = if (hasFilters) {
        "Prueba limpiando algunos filtros para descubrir más mascotas cerca de ti."
      } else {
        "Sé la primera persona en publicar una mascota que busca un hogar responsable."
      },
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(16.dp))
    if (hasFilters) {
      OutlinedButton(
        onClick = onResetFilters,
        shape = RoundedCornerShape(50),
      ) {
        Text("Limpiar filtros")
      }
    } else {
      Button(
        onClick = onPublishClick,
        shape = RoundedCornerShape(50),
      ) {
        Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
        Spacer(modifier = Modifier.width(6.dp))
        Text("Dar en adopción")
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AdoptionFiltersBottomSheet(
  currentFilters: AdoptionFilterState,
  onUpdateFilters: ((AdoptionFilterState) -> AdoptionFilterState) -> Unit,
  onReset: () -> Unit,
  onDismiss: () -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  val lavenderBg = if (isDark) DarkLavenderContainer else LavenderPastel
  val lavenderInk = if (isDark) DarkLavenderInk else LavenderDeepInk
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val chipColors = FilterChipDefaults.filterChipColors(
    containerColor = MaterialTheme.colorScheme.surface,
    labelColor = MaterialTheme.colorScheme.onSurface,
    iconColor = MaterialTheme.colorScheme.onSurface,
    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
  )

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Filtrar adopciones",
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        TextButton(
          onClick = onReset,
          modifier = Modifier.testTag("adoption_filters_reset_button"),
        ) {
          Text("Limpiar todo", color = MaterialTheme.colorScheme.primary)
        }
      }

      // Tipo de mascota
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Tipo de mascota",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          FilterChip(
            selected = currentFilters.animalType == null,
            onClick = { onUpdateFilters { it.copy(animalType = null) } },
            label = { Text("Todos") },
            colors = FilterChipDefaults.filterChipColors(
              containerColor = MaterialTheme.colorScheme.surface,
              labelColor = MaterialTheme.colorScheme.onSurface,
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            modifier = Modifier.testTag("adoption_sheet_filter_all"),
          )
          AdoptionAnimalType.entries.forEach { animalOption ->
            val selected = currentFilters.animalType == animalOption
            val labelPlural = when (animalOption) {
              AdoptionAnimalType.DOG -> "Perros"
              AdoptionAnimalType.CAT -> "Gatos"
              AdoptionAnimalType.OTHER -> "Otros"
            }
            FilterChip(
              selected = selected,
              onClick = {
                onUpdateFilters {
                  it.copy(animalType = if (selected) null else animalOption)
                }
              },
              label = { Text(labelPlural) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Rounded.Pets,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              colors = chipColors,
              modifier = Modifier.testTag("adoption_sheet_filter_${animalOption.key}"),
            )
          }
        }
      }

      // Sexo
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Sexo",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          PetSex.entries.forEach { sexOption ->
            val selected = currentFilters.sex == sexOption
            FilterChip(
              selected = selected,
              onClick = {
                onUpdateFilters { it.copy(sex = if (selected) null else sexOption) }
              },
              label = { Text(sexOption.labelEs) },
              colors = chipColors,
            )
          }
        }
      }

      // Edad
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Edad",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          PetAgeGroup.entries.forEach { ageOption ->
            val selected = currentFilters.ageGroup == ageOption
            FilterChip(
              selected = selected,
              onClick = {
                onUpdateFilters { it.copy(ageGroup = if (selected) null else ageOption) }
              },
              label = { Text(ageOption.labelEs) },
              colors = chipColors,
            )
          }
        }
      }

      // Tamaño
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Tamaño",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          PetSize.entries.forEach { sizeOption ->
            val selected = currentFilters.size == sizeOption
            FilterChip(
              selected = selected,
              onClick = {
                onUpdateFilters { it.copy(size = if (selected) null else sizeOption) }
              },
              label = { Text(sizeOption.labelEs) },
              colors = chipColors,
            )
          }
        }
      }

      // Salud y estado
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Cuidados y estado",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          FilterChip(
            selected = currentFilters.onlyVaccinated,
            onClick = { onUpdateFilters { it.copy(onlyVaccinated = !it.onlyVaccinated) } },
            label = { Text("Vacunado") },
            colors = chipColors,
          )
          FilterChip(
            selected = currentFilters.onlySterilized,
            onClick = { onUpdateFilters { it.copy(onlySterilized = !it.onlySterilized) } },
            label = { Text("Esterilizado") },
            colors = chipColors,
          )
          FilterChip(
            selected = currentFilters.showAdopted,
            onClick = { onUpdateFilters { it.copy(showAdopted = !it.showAdopted) } },
            label = { Text("Ver ya adoptados") },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              containerColor = MaterialTheme.colorScheme.surface,
              labelColor = MaterialTheme.colorScheme.onSurface,
              iconColor = MaterialTheme.colorScheme.onSurface,
              selectedContainerColor = lavenderBg,
              selectedLabelColor = lavenderInk,
              selectedLeadingIconColor = lavenderInk,
            ),
          )
        }
      }

      Button(
        onClick = onDismiss,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.secondary,
          contentColor = MaterialTheme.colorScheme.onSecondary,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("apply_adoption_filters_button"),
      ) {
        Text("Aplicar filtros")
      }
    }
  }
}

@Composable
internal fun AdoptionPhotoImage(
  photoBase64: String,
  contentDescription: String,
  blurred: Boolean = false,
  reportCount: Long = 0L,
  compactBlurOverlay: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val bitmap by produceState<Bitmap?>(initialValue = null, photoBase64, blurred) {
    value = withContext(Dispatchers.Default) {
      val decoded = MediaHelper.decodeBase64Bitmap(photoBase64) ?: return@withContext null
      if (blurred) MediaHelper.createBlurredPreviewBitmap(decoded) else decoded
    }
  }
  if (bitmap != null) {
    val imgModifier = if (blurred && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      Modifier.fillMaxSize().blur(22.dp)
    } else {
      Modifier.fillMaxSize()
    }
    Box(modifier = modifier) {
      Image(
        bitmap = bitmap!!.asImageBitmap(),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = imgModifier,
      )
      if (blurred) {
        ModeratedBlurOverlay(
          reportCount = reportCount,
          compact = compactBlurOverlay,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  } else {
    Box(
      contentAlignment = Alignment.Center,
      modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
      Icon(
        imageVector = Icons.Rounded.Pets,
        contentDescription = contentDescription,
        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
        modifier = Modifier.size(36.dp),
      )
    }
  }
}
