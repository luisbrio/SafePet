package com.example.util

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode(
  val key: String,
  val labelEs: String,
) {
  SYSTEM("system", "Sistema"),
  LIGHT("light", "Claro"),
  DARK("dark", "Oscuro");

  companion object {
    fun fromKey(key: String?): ThemeMode {
      return entries.firstOrNull { it.key == key } ?: SYSTEM
    }
  }
}

object ThemePreferences {
  private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")

  fun themeModeFlow(context: Context): Flow<ThemeMode> {
    return context.applicationContext.safepetPrefs.data.map { prefs ->
      ThemeMode.fromKey(prefs[KEY_THEME_MODE])
    }
  }

  suspend fun setThemeMode(context: Context, mode: ThemeMode) {
    context.applicationContext.safepetPrefs.edit { prefs ->
      prefs[KEY_THEME_MODE] = mode.key
    }
  }

  fun resolveIsDark(mode: ThemeMode, systemInDarkTheme: Boolean): Boolean {
    return when (mode) {
      ThemeMode.SYSTEM -> systemInDarkTheme
      ThemeMode.LIGHT -> false
      ThemeMode.DARK -> true
    }
  }
}
