package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

object LegalPreferences {
  const val CURRENT_TERMS_VERSION = "1.1"
  const val LEY_21020_URL = "https://www.bcn.cl/leychile/navegar?idNorma=1106037"

  private val KEY_TERMS_ACCEPTED_VERSION = stringPreferencesKey("terms_accepted_version")
  private val KEY_TERMS_ACCEPTED_AT_MS = longPreferencesKey("terms_accepted_at_ms")

  fun isCurrentTermsAcceptedFlow(context: Context): Flow<Boolean> {
    return context.applicationContext.safepetPrefs.data.map { prefs ->
      prefs[KEY_TERMS_ACCEPTED_VERSION] == CURRENT_TERMS_VERSION
    }
  }

  suspend fun isCurrentTermsAccepted(context: Context): Boolean {
    return isCurrentTermsAcceptedFlow(context).first()
  }

  suspend fun getAcceptedTimestampMillis(context: Context): Long? {
    val prefs = context.applicationContext.safepetPrefs.data.first()
    return if (prefs[KEY_TERMS_ACCEPTED_VERSION] == CURRENT_TERMS_VERSION) {
      prefs[KEY_TERMS_ACCEPTED_AT_MS]
    } else {
      null
    }
  }

  suspend fun acceptCurrentTerms(context: Context) {
    context.applicationContext.safepetPrefs.edit { prefs ->
      prefs[KEY_TERMS_ACCEPTED_VERSION] = CURRENT_TERMS_VERSION
      prefs[KEY_TERMS_ACCEPTED_AT_MS] = System.currentTimeMillis()
    }
  }

  fun openExternalLegalUrl(context: Context, url: String = LEY_21020_URL): Boolean {
    return runCatching {
      val uri = Uri.parse(url.trim())
      if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) {
        return false
      }
      val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(intent)
      true
    }.getOrDefault(false)
  }
}
