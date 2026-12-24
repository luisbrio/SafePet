package com.example.util

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class MapLogoVariant(
  val key: String,
  val label: String,
  val aspectRatio: Float,
) {
  CLASSIC(
    key = "classic",
    label = "Clásico",
    aspectRatio = 732f / 180f,
  ),
  STICKER_R(
    key = "sticker_r",
    label = "Borde blanco",
    aspectRatio = 776f / 224f,
  ),
  ;

  companion object {
    fun fromKey(raw: String?): MapLogoVariant {
      return entries.firstOrNull { it.key == raw } ?: STICKER_R
    }
  }
}

object LogoTestPreferences {
  private val KEY_MAP_LOGO_VARIANT = stringPreferencesKey("map_logo_variant")

  fun mapLogoVariantFlow(context: Context): Flow<MapLogoVariant> {
    return context.applicationContext.safepetPrefs.data.map { prefs ->
      MapLogoVariant.fromKey(prefs[KEY_MAP_LOGO_VARIANT])
    }
  }

  suspend fun setMapLogoVariant(context: Context, variant: MapLogoVariant) {
    context.applicationContext.safepetPrefs.edit { prefs ->
      prefs[KEY_MAP_LOGO_VARIANT] = variant.key
    }
  }
}
