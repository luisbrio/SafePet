package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.configureAppCheck
import com.example.auth.AuthManager
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MainFeatureScreen
import com.example.ui.screens.TermsAcceptanceScreen
import com.example.ui.theme.CreamCanvas
import com.example.ui.theme.SafePetTheme
import com.example.util.LegalPreferences
import com.example.util.NearbyNotificationManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {

  private var pendingPostId by mutableStateOf<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    NearbyNotificationManager.ensureChannel(this)
    pendingPostId = intent?.getStringExtra(NearbyNotificationManager.EXTRA_POST_ID)

    setContent {
      SafePetTheme {
        AppNavigation(
          initialOpenPostId = pendingPostId,
          onConsumeInitialPostId = { pendingPostId = null },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    val postId = intent.getStringExtra(NearbyNotificationManager.EXTRA_POST_ID)
    if (!postId.isNullOrBlank()) {
      pendingPostId = postId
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
      Surface(color = CreamCanvas, modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize())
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
