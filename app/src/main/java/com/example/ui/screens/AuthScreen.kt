package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.AuthManager
import com.example.ui.theme.AuthAlertPillBg
import com.example.ui.theme.AuthAlertPillInk
import com.example.ui.theme.AuthGoogleInk
import com.example.ui.theme.AuthGooglePill
import com.example.ui.theme.AuthGooglePillBorder
import com.example.ui.theme.AuthMapPillBg
import com.example.ui.theme.AuthMapPillInk
import com.example.ui.theme.AuthMediaPillBg
import com.example.ui.theme.AuthMediaPillInk
import com.example.ui.theme.AuthPeachBottom
import com.example.ui.theme.AuthPeachTop
import com.example.ui.theme.DarkAuthPeachBottom
import com.example.ui.theme.DarkAuthPeachTop
import com.example.ui.theme.DarkLavenderContainer
import com.example.ui.theme.DarkLavenderInk
import com.example.ui.theme.DeepCharcoalInk
import com.example.ui.theme.HoneyDeepInk
import com.example.ui.theme.HoneyPastelContainer
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MintDeepInk
import com.example.ui.theme.MintPastelContainer
import com.example.util.MediaHelper

private const val WORDMARK_ASPECT_RATIO = 732f / 180f

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
  onAuthSuccess: () -> Unit,
) {
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var isLoadingGoogle by remember { mutableStateOf(false) }
  var isCheckingAuto by remember { mutableStateOf(true) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var showReadOnlyTerms by remember { mutableStateOf(false) }

  val heroCutout by produceState<Bitmap?>(initialValue = null, context) {
    value = MediaHelper.decodeTransparentEdgeCutout(context, R.drawable.img_auth_hero, maxDimension = 900)
  }

  val isBusy = isLoadingGoogle || isCheckingAuto

  LaunchedEffect(Unit) {
    AuthManager.attemptAutoSignIn(
      context = context,
      credentialManager = credentialManager,
      onAuthSuccess = {
        isCheckingAuto = false
        onAuthSuccess()
      },
      onUnauthenticated = {
        isCheckingAuto = false
      },
      scope = scope,
    )
  }

  val isDark = LocalIsDarkTheme.current
  val bgTop = if (isDark) DarkAuthPeachTop else AuthPeachTop
  val bgBottom = if (isDark) DarkAuthPeachBottom else AuthPeachBottom
  val subtitleColor = if (isDark) MaterialTheme.colorScheme.onBackground else DeepCharcoalInk
  val termsColor = if (isDark) MaterialTheme.colorScheme.primary else AuthGoogleInk.copy(alpha = 0.85f)

  Box(modifier = Modifier.fillMaxSize()) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .background(
        Brush.verticalGradient(
          colors = listOf(bgTop, bgBottom)
        )
      )
      .statusBarsPadding()
      .navigationBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    val availableHeight = maxHeight
    val availableWidth = maxWidth.coerceAtMost(560.dp)
    val wordmarkWidth = (availableWidth - 20.dp).coerceAtLeast(220.dp)
    val wordmarkHeight = wordmarkWidth / WORDMARK_ASPECT_RATIO
    val heroOverlapTop = wordmarkHeight * 0.66f
    val heroHeight = minOf(availableWidth * 0.92f, availableHeight * 0.44f).coerceIn(190.dp, 410.dp)

    Column(
      modifier = Modifier
        .widthIn(max = 560.dp)
        .fillMaxSize()
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(top = 10.dp, bottom = 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Actual SafePet wordmark PNG overlapped slightly at its lower edge by the borderless hero illustration
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 6.dp),
        contentAlignment = Alignment.TopCenter,
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_safepet_wordmark),
          contentDescription = stringResource(R.string.auth_title),
          contentScale = ContentScale.Fit,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .aspectRatio(WORDMARK_ASPECT_RATIO)
            .testTag("auth_wordmark_logo"),
        )

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = heroOverlapTop)
            .height(heroHeight),
          contentAlignment = Alignment.Center,
        ) {
          heroCutout?.let { bmp ->
            Image(
              bitmap = bmp.asImageBitmap(),
              contentDescription = "Ilustración de reencuentro feliz con perro, gato, conejo y periquito",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize(),
            )
          }
        }
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Spacer(modifier = Modifier.height(10.dp))

        Text(
          text = stringResource(R.string.auth_subtitle),
          style = MaterialTheme.typography.titleMedium.copy(
            fontSize = 16.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Bold,
          ),
          color = subtitleColor,
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(horizontal = 4.dp),
        )

        Spacer(modifier = Modifier.height(20.dp))

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          maxItemsInEachRow = 2,
          modifier = Modifier.fillMaxWidth(),
        ) {
          PastelFeaturePill(
            icon = Icons.Rounded.LocationOn,
            label = "Mapa GPS",
            containerColor = if (isDark) HoneyDeepInk else AuthMapPillBg,
            contentColor = if (isDark) HoneyPastelContainer else AuthMapPillInk,
          )
          PastelFeaturePill(
            icon = Icons.Rounded.PhotoCamera,
            label = "Fotos y videos",
            containerColor = if (isDark) MintDeepInk else AuthMediaPillBg,
            contentColor = if (isDark) MintPastelContainer else AuthMediaPillInk,
          )
          PastelFeaturePill(
            icon = Icons.Rounded.NotificationsActive,
            label = "Alertas cercanas",
            containerColor = if (isDark) DarkLavenderContainer else AuthAlertPillBg,
            contentColor = if (isDark) DarkLavenderInk else AuthAlertPillInk,
          )
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (errorMessage != null) {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .fillMaxWidth()
              .padding(bottom = 14.dp)
              .testTag("auth_error_banner"),
          ) {
            Text(
              text = errorMessage!!,
              color = MaterialTheme.colorScheme.onErrorContainer,
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.padding(14.dp),
              textAlign = TextAlign.Center,
            )
          }
        }

        Button(
          onClick = {
            focusManager.clearFocus()
            errorMessage = null
            isLoadingGoogle = true
            AuthManager.onGoogleSignInClicked(
              context = context,
              credentialManager = credentialManager,
              onAuthSuccess = {
                isLoadingGoogle = false
                onAuthSuccess()
              },
              onAuthError = { msg ->
                isLoadingGoogle = false
                errorMessage = msg
              },
              scope = scope,
              onAuthCancelled = {
                isLoadingGoogle = false
              },
            )
          },
          enabled = !isBusy,
          shape = RoundedCornerShape(50),
          border = BorderStroke(1.dp, if (isDark) MaterialTheme.colorScheme.outline else AuthGooglePillBorder),
          colors = ButtonDefaults.buttonColors(
            containerColor = if (isDark) MaterialTheme.colorScheme.primary else AuthGooglePill,
            contentColor = if (isDark) MaterialTheme.colorScheme.onPrimary else AuthGoogleInk,
            disabledContainerColor = (if (isDark) MaterialTheme.colorScheme.primary else AuthGooglePill).copy(alpha = 0.72f),
            disabledContentColor = (if (isDark) MaterialTheme.colorScheme.onPrimary else AuthGoogleInk).copy(alpha = 0.75f),
          ),
          elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 2.dp,
            pressedElevation = 0.dp,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .testTag("google_sign_in_button"),
        ) {
          if (isLoadingGoogle || isCheckingAuto) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              color = if (isDark) MaterialTheme.colorScheme.onPrimary else AuthGoogleInk,
              strokeWidth = 2.4.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
              text = if (isCheckingAuto) "Verificando sesión..." else "Conectando con Google...",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
          } else {
            Icon(
              imageVector = Icons.Rounded.AccountCircle,
              contentDescription = null,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = stringResource(R.string.auth_google_button),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        TextButton(
          onClick = { showReadOnlyTerms = true },
          modifier = Modifier.testTag("auth_view_terms_button"),
        ) {
          Text(
            text = "Términos y Condiciones • Ley N° 21.020 (Chile)",
            style = MaterialTheme.typography.labelLarge.copy(
              textDecoration = TextDecoration.Underline,
              fontWeight = FontWeight.SemiBold,
            ),
            color = termsColor,
            textAlign = TextAlign.Center,
          )
        }
      }
    }
  }

    if (showReadOnlyTerms) {
      TermsAcceptanceScreen(
        isReadOnly = true,
        onBack = { showReadOnlyTerms = false },
      )
    }
  }
}

@Composable
private fun PastelFeaturePill(
  icon: ImageVector,
  label: String,
  containerColor: Color,
  contentColor: Color,
) {
  Surface(
    color = containerColor,
    shape = RoundedCornerShape(50),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = contentColor,
        modifier = Modifier.size(16.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        color = contentColor,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
      )
    }
  }
}
