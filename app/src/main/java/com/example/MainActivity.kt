package com.example

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.configureAppCheck
import com.example.auth.AuthManager
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MainFeatureScreen
import com.example.ui.screens.TermsAcceptanceScreen
import com.example.ui.theme.SafePetTheme
import com.example.util.LegalPreferences
import com.example.util.NearbyNotificationManager
import com.example.util.ThemeMode
import com.example.util.ThemePreferences
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {

  private var pendingPostId by mutableStateOf<String?>(null)

  private fun sanitizePostIdExtra(intent: Intent?): String? {
    val raw = intent?.getStringExtra(NearbyNotificationManager.EXTRA_POST_ID)?.trim()
    return raw?.takeIf { SAFE_POST_ID_REGEX.matches(it) }
  }

  private fun applyAdaptiveOrientation(configuration: Configuration) {
    val targetOrientation = resolveRequestedOrientation(configuration)
    if (requestedOrientation != targetOrientation) {
      requestedOrientation = targetOrientation
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    applyAdaptiveOrientation(resources.configuration)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    NearbyNotificationManager.ensureChannel(this)
    pendingPostId = sanitizePostIdExtra(intent)

    setContent {
      val configuration = LocalConfiguration.current
      val themeModeFlow = remember(this) { ThemePreferences.themeModeFlow(this) }
      val themeMode by themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
      val isDarkTheme = ThemePreferences.resolveIsDark(themeMode, isSystemInDarkTheme())
      val view = LocalView.current

      SideEffect {
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !isDarkTheme
        controller.isAppearanceLightNavigationBars = !isDarkTheme
      }

      LaunchedEffect(configuration) {
        applyAdaptiveOrientation(configuration)
      }
      SafePetTheme(darkTheme = isDarkTheme) {
        AppNavigation(
          initialOpenPostId = pendingPostId,
          onConsumeInitialPostId = { pendingPostId = null },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    val postId = sanitizePostIdExtra(intent)
    if (postId != null) {
      pendingPostId = postId
    }
  }

  companion object {
    private val SAFE_POST_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
    internal const val TABLET_MIN_SMALLEST_WIDTH_DP = 600

    internal fun isCompactPhoneScreen(configuration: Configuration): Boolean {
      val smallestWidthDp = configuration.smallestScreenWidthDp
      if (smallestWidthDp > 0) {
        return smallestWidthDp < TABLET_MIN_SMALLEST_WIDTH_DP
      }
      return configuration.screenWidthDp < TABLET_MIN_SMALLEST_WIDTH_DP ||
        configuration.screenHeightDp < TABLET_MIN_SMALLEST_WIDTH_DP
    }

    internal fun resolveRequestedOrientation(configuration: Configuration): Int {
      return if (isCompactPhoneScreen(configuration)) {
        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
      } else {
        ActivityInfo.SCREEN_ORIENTATION_FULL_USER
      }
    }
  }
}

@Composable
fun AppNavigation(
  initialOpenPostId: String?,
  onConsumeInitialPostId: () -> Unit,
) {
  val context = LocalContext.current
  val termsFlow = remember(context) { LegalPreferences.isCurrentTermsAcceptedFlow(context) }
  val termsAccepted by termsFlow.collectAsStateWithLifecycle(initialValue = null)

  val auth = Firebase.auth
  val currentUser by AuthManager.authStateFlow(auth)
    .collectAsStateWithLifecycle(initialValue = auth.currentUser)

  when (termsAccepted) {
    null -> {
      Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.fillMaxSize(),
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_safepet_wordmark_sticker),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .widthIn(max = 260.dp)
              .fillMaxWidth(0.62f)
              .aspectRatio(776f / 224f)
              .testTag("splash_loading_logo"),
          )
        }
      }
    }
    false -> {
      TermsAcceptanceScreen(
        isReadOnly = false,
        onAccepted = { /* DataStore flow updates termsAccepted automatically */ },
      )
    }
    true -> {
      val user = currentUser
      if (user == null) {
        AuthScreen(
          onAuthSuccess = { /* AuthStateListener drives navigation */ }
        )
      } else {
        key(user.uid) {
          MainFeatureScreen(
            currentUserId = user.uid,
            initialOpenPostId = initialOpenPostId,
            onConsumeInitialPostId = onConsumeInitialPostId,
          )
        }
      }
    }
  }
}
