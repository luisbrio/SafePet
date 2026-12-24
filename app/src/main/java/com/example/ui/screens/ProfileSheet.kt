package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.PetPost
import com.example.data.model.UserProfile
import com.example.ui.components.CategoryPill
import com.example.ui.components.PostMediaThumbnail
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.CoralDeepInk
import com.example.ui.theme.CoralPastelContainer
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CreamCanvas
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.SoftClayOutline
import com.example.ui.theme.WarmBlushSurface
import com.example.ui.theme.WarmTaupe
import com.example.util.CompanionPet
import com.example.util.MapLogoVariant
import kotlin.math.roundToInt

@Composable
fun ProfileSheet(
  currentUserId: String,
  userEmail: String?,
  userProfile: UserProfile?,
  allPosts: List<PetPost>,
  onSaveProfile: (displayName: String, neighborhood: String) -> Unit,
  onSelectPost: (PetPost) -> Unit,
  onSignOut: () -> Unit,
  onDismiss: () -> Unit,
  chatsCount: Int = 0,
  onOpenMessages: (() -> Unit)? = null,
  blockedCount: Int = 0,
  onOpenBlockedUsers: (() -> Unit)? = null,
  onOpenTerms: (() -> Unit)? = null,
  selectedCompanion: CompanionPet = CompanionPet.CAT,
  onSelectCompanion: (CompanionPet) -> Unit = {},
  selectedMapLogo: MapLogoVariant = MapLogoVariant.STICKER_R,
  onSelectMapLogo: ((MapLogoVariant) -> Unit)? = null,
) {
  BackHandler { onDismiss() }

  var displayName by remember(userProfile?.displayName) {
    mutableStateOf(userProfile?.displayName.orEmpty())
  }
  var neighborhood by remember(userProfile?.neighborhood) {
    mutableStateOf(userProfile?.neighborhood.orEmpty())
  }

  val myPosts = remember(allPosts, currentUserId) {
    allPosts.filter { it.authorId == currentUserId }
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
          text = "Mi perfil",
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.weight(1f),
        )
      }

      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(horizontal = 20.dp)
          .testTag("profile_lazy_column"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        item {
          Surface(
            color = WarmBlushSurface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, SoftClayOutline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              if (!userProfile?.photoUrl.isNullOrBlank()) {
                AsyncImage(
                  model = userProfile?.photoUrl,
                  contentDescription = "Foto de perfil",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape),
                )
              } else {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(72.dp)
                    .background(CoralPastelContainer, CircleShape),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Pets,
                    contentDescription = null,
                    tint = CoralDeepInk,
                    modifier = Modifier.size(34.dp),
                  )
                }
              }

              if (!userEmail.isNullOrBlank()) {
                Text(
                  text = userEmail,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              OutlinedTextField(
                value = displayName,
                onValueChange = { if (it.length <= 60) displayName = it },
                label = { Text("Nombre visible") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                  focusedContainerColor = Color.White,
                  unfocusedContainerColor = Color.White,
                  focusedTextColor = EspressoInk,
                  unfocusedTextColor = EspressoInk,
                  focusedLabelColor = CoralPrimary,
                  unfocusedLabelColor = WarmTaupe,
                  cursorColor = CoralPrimary,
                ),
                modifier = Modifier.fillMaxWidth(),
              )

              OutlinedTextField(
                value = neighborhood,
                onValueChange = { if (it.length <= 100) neighborhood = it },
                label = { Text("Barrio o comuna (opcional)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                  focusedContainerColor = Color.White,
                  unfocusedContainerColor = Color.White,
                  focusedTextColor = EspressoInk,
                  unfocusedTextColor = EspressoInk,
                  focusedLabelColor = CoralPrimary,
                  unfocusedLabelColor = WarmTaupe,
                  cursorColor = CoralPrimary,
                ),
                modifier = Modifier.fillMaxWidth(),
              )

              Button(
                onClick = { onSaveProfile(displayName, neighborhood) },
                enabled = displayName.trim().isNotEmpty(),
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text("Guardar cambios")
              }
            }
          }
        }

        item {
          CompanionPetSelectorCard(
            selectedCompanion = selectedCompanion,
            onSelectCompanion = onSelectCompanion,
          )
        }

        if (onSelectMapLogo != null) {
          item {
            MapLogoSelectorCard(
              selectedLogo = selectedMapLogo,
              onSelectLogo = onSelectMapLogo,
            )
          }
        }

        if (onOpenMessages != null) {
          item {
            Surface(
              color = Color.White,
              shape = RoundedCornerShape(20.dp),
              border = BorderStroke(1.dp, SoftClayOutline),
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenMessages() }
                .testTag("profile_messages_button"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(40.dp)
                    .background(CoralPastelContainer, CircleShape),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.MailOutline,
                    contentDescription = null,
                    tint = CoralDeepInk,
                    modifier = Modifier.size(20.dp),
                  )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Mensajes privados",
                    style = MaterialTheme.typography.titleSmall,
                  )
                  Text(
                    text = if (chatsCount > 0) "$chatsCount conversaciones privadas (solo texto)" else "Chats directos y de adopción",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (chatsCount > 0) {
                  Badge(containerColor = MaterialTheme.colorScheme.primary) {
                    Text(chatsCount.coerceAtMost(99).toString())
                  }
                }
              }
            }
          }
        }

        if (onOpenBlockedUsers != null) {
          item {
            Surface(
              color = Color.White,
              shape = RoundedCornerShape(20.dp),
              border = BorderStroke(1.dp, SoftClayOutline),
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenBlockedUsers() }
                .testTag("profile_blocked_users_button"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(40.dp)
                    .background(WarmBlushSurface, CircleShape),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Block,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                  )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Usuarios bloqueados",
                    style = MaterialTheme.typography.titleSmall,
                  )
                  Text(
                    text = if (blockedCount > 0) "$blockedCount bloqueados" else "Administrar bloqueos de chat",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        if (onOpenTerms != null) {
          item {
            Surface(
              color = Color.White,
              shape = RoundedCornerShape(20.dp),
              border = BorderStroke(1.dp, SoftClayOutline),
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenTerms() }
                .testTag("profile_terms_button"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(40.dp)
                    .background(WarmBlushSurface, CircleShape),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Gavel,
                    contentDescription = null,
                    tint = CoralDeepInk,
                    modifier = Modifier.size(20.dp),
                  )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Términos de Uso y Ley 21.020",
                    style = MaterialTheme.typography.titleSmall,
                  )
                  Text(
                    text = "Condiciones legales en Chile y enlace oficial",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        item {
          Text(
            text = "Mis publicaciones (${myPosts.size})",
            style = MaterialTheme.typography.titleMedium,
          )
        }

        if (myPosts.isEmpty()) {
          item {
            Surface(
              color = Color.White,
              shape = RoundedCornerShape(18.dp),
              border = BorderStroke(1.dp, SoftClayOutline),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "Aún no has publicado reportes. Usa el botón Publicar en el mapa para ayudar a una mascota.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else {
          items(myPosts, key = { it.id }) { post ->
            Surface(
              color = Color.White,
              shape = RoundedCornerShape(18.dp),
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
                  modifier = Modifier.size(56.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  CategoryPill(category = post.postCategory, isResolved = post.isResolved)
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    text = post.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = formatRelativeTime(post.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        item {
          OutlinedButton(
            onClick = onSignOut,
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
            colors = ButtonDefaults.outlinedButtonColors(
              contentColor = MaterialTheme.colorScheme.error,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 8.dp)
              .height(50.dp)
              .testTag("sign_out_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Logout,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Cerrar sesión")
          }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
      }
    }
  }
}

@Composable
private fun CompanionPetSelectorCard(
  selectedCompanion: CompanionPet,
  onSelectCompanion: (CompanionPet) -> Unit,
) {
  val catSheet = ImageBitmap.imageResource(id = R.drawable.cat_companion_sheet)
  val dogSheet = ImageBitmap.imageResource(id = R.drawable.dog_companion_sheet)

  Surface(
    color = Color.White,
    shape = RoundedCornerShape(20.dp),
    border = BorderStroke(1.dp, SoftClayOutline),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("companion_selector_card"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Mascota compañera",
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = EspressoInk,
        )
        Text(
          text = "Elige quién te acompaña caminando sobre la barra inferior",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        CompanionPet.entries.forEach { pet ->
          val selected = pet == selectedCompanion
          Surface(
            color = if (selected) CoralPastelContainer else WarmBlushSurface.copy(alpha = 0.55f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
              width = if (selected) 1.5.dp else 1.dp,
              color = if (selected) CoralPrimary else SoftClayOutline,
            ),
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(16.dp))
              .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = { onSelectCompanion(pet) },
              )
              .testTag("companion_option_${pet.key}"),
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            ) {
              when (pet) {
                CompanionPet.CAT -> {
                  Canvas(modifier = Modifier.size(32.dp)) {
                    val cw = catSheet.width / 6
                    val ch = catSheet.height / 7
                    val scale = minOf(size.width / cw, size.height / ch)
                    val dstW = (cw * scale).roundToInt().coerceAtLeast(1)
                    val dstH = (ch * scale).roundToInt().coerceAtLeast(1)
                    val dstX = ((size.width - dstW) / 2f).roundToInt()
                    val dstY = (size.height - dstH).roundToInt()
                    drawImage(
                      image = catSheet,
                      srcOffset = IntOffset(5 * cw, 5 * ch),
                      srcSize = IntSize(cw, ch),
                      dstOffset = IntOffset(dstX, dstY),
                      dstSize = IntSize(dstW, dstH),
                      filterQuality = FilterQuality.None,
                    )
                  }
                }
                CompanionPet.DOG -> {
                  Canvas(modifier = Modifier.size(32.dp)) {
                    val cw = dogSheet.width / 6
                    val ch = dogSheet.height / 10
                    val scale = minOf(size.width / cw, size.height / ch)
                    val dstW = (cw * scale).roundToInt().coerceAtLeast(1)
                    val dstH = (ch * scale).roundToInt().coerceAtLeast(1)
                    val dstX = ((size.width - dstW) / 2f).roundToInt()
                    val dstY = (size.height - dstH).roundToInt()
                    drawImage(
                      image = dogSheet,
                      srcOffset = IntOffset(3 * cw, 3 * ch),
                      srcSize = IntSize(cw, ch),
                      dstOffset = IntOffset(dstX, dstY),
                      dstSize = IntSize(dstW, dstH),
                      filterQuality = FilterQuality.None,
                    )
                  }
                }
                CompanionPet.NONE -> {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(32.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.VisibilityOff,
                      contentDescription = null,
                      tint = if (selected) CoralDeepInk else WarmTaupe,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
              }

              Text(
                text = pet.label,
                style = MaterialTheme.typography.labelMedium.copy(
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) CoralDeepInk else EspressoInk,
                maxLines = 1,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MapLogoSelectorCard(
  selectedLogo: MapLogoVariant,
  onSelectLogo: (MapLogoVariant) -> Unit,
) {
  Surface(
    color = Color.White,
    shape = RoundedCornerShape(20.dp),
    border = BorderStroke(1.dp, SoftClayOutline),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("logo_selector_card"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Logo del mapa (prueba)",
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = EspressoInk,
        )
        Text(
          text = "Alterna para comparar su visibilidad en la barra superior del mapa",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        MapLogoVariant.entries.forEach { variant ->
          val selected = variant == selectedLogo
          Surface(
            color = if (selected) CoralPastelContainer else WarmBlushSurface.copy(alpha = 0.55f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
              width = if (selected) 1.5.dp else 1.dp,
              color = if (selected) CoralPrimary else SoftClayOutline,
            ),
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(16.dp))
              .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = { onSelectLogo(variant) },
              )
              .testTag("logo_option_${variant.key}"),
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            ) {
              // Subtle contrasted surface so the white sticker outline stays clearly visible inside Profile
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(40.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(SoftClayOutline.copy(alpha = 0.65f))
                  .padding(horizontal = 8.dp, vertical = 4.dp),
              ) {
                val resId = when (variant) {
                  MapLogoVariant.CLASSIC -> R.drawable.img_safepet_wordmark
                  MapLogoVariant.STICKER_R -> R.drawable.img_safepet_wordmark_sticker
                }
                Image(
                  painter = painterResource(id = resId),
                  contentDescription = "Vista previa de logo ${variant.label}",
                  contentScale = ContentScale.Fit,
                  modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(variant.aspectRatio),
                )
              }

              Text(
                text = variant.label,
                style = MaterialTheme.typography.labelMedium.copy(
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) CoralDeepInk else EspressoInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}
