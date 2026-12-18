package com.example.util

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class CompanionPet(
  val key: String,
  val label: String,
) {
  CAT(key = "cat", label = "Gatito"),
  DOG(key = "dog", label = "Perrito"),
  NONE(key = "none", label = "Ninguno"),
  ;

  companion object {
    fun fromKey(raw: String?): CompanionPet {
      return entries.firstOrNull { it.key == raw } ?: CAT
    }
  }
}

object CompanionPreferences {
  private val KEY_COMPANION_PET = stringPreferencesKey("companion_pet")

  fun companionPetFlow(context: Context): Flow<CompanionPet> {
    return context.applicationContext.safepetPrefs.data.map { prefs ->
      CompanionPet.fromKey(prefs[KEY_COMPANION_PET])
    }
  }

  suspend fun getCompanionPet(context: Context): CompanionPet {
    val prefs = context.applicationContext.safepetPrefs.data.first()
    return CompanionPet.fromKey(prefs[KEY_COMPANION_PET])
  }

  suspend fun setCompanionPet(context: Context, pet: CompanionPet) {
    context.applicationContext.safepetPrefs.edit { prefs ->
      prefs[KEY_COMPANION_PET] = pet.key
    }
  }
}
