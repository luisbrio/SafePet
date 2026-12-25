package com.example.util

import com.example.data.model.AdoptionPost
import com.example.data.model.PetPost
import com.google.firebase.Timestamp
import kotlin.math.ceil

sealed interface ExpirationState {
  data object Inactive : ExpirationState
  data class Active(val daysRemaining: Int, val expiresAtMs: Long) : ExpirationState
  data class ExpiringSoon(val daysRemaining: Int, val expiresAtMs: Long) : ExpirationState
  data class Expired(val expiresAtMs: Long) : ExpirationState
}

/**
 * Política de ciclo de vida por inactividad para publicaciones y adopciones de SafePet:
 * - Vencimiento automático tras 14 días sin actividad.
 * - Aviso previo desde 3 días antes del cierre.
 * - Extensión de +7 días por cada confirmación del creador.
 */
object PostExpirationPolicy {

  const val INACTIVITY_LIMIT_DAYS = 14L
  const val WARNING_LEAD_DAYS = 3L
  const val EXTENSION_DAYS = 7L

  const val DAY_MS = 24L * 60L * 60L * 1000L
  const val INACTIVITY_LIMIT_MS = INACTIVITY_LIMIT_DAYS * DAY_MS
  const val WARNING_LEAD_MS = WARNING_LEAD_DAYS * DAY_MS
  const val EXTENSION_MS = EXTENSION_DAYS * DAY_MS

  fun initialExpiryTimestamp(nowMs: Long = System.currentTimeMillis()): Timestamp {
    return timestampFromMillis(nowMs + INACTIVITY_LIMIT_MS)
  }

  fun extendedExpiryTimestamp(
    currentExpiresAtMs: Long?,
    nowMs: Long = System.currentTimeMillis(),
  ): Timestamp {
    return timestampFromMillis(computeExtendedExpiryMs(currentExpiresAtMs, nowMs))
  }

  fun computeExtendedExpiryMs(
    currentExpiresAtMs: Long?,
    nowMs: Long = System.currentTimeMillis(),
  ): Long {
    val base = if (currentExpiresAtMs != null && currentExpiresAtMs > nowMs) {
      currentExpiresAtMs
    } else {
      nowMs
    }
    return base + EXTENSION_MS
  }

  fun effectiveExpiresAtMs(
    expiresAt: Timestamp?,
    updatedAt: Timestamp?,
    createdAt: Timestamp?,
  ): Long? {
    if (expiresAt != null) return expiresAt.toDate().time
    val fallbackBase = (updatedAt ?: createdAt)?.toDate()?.time ?: return null
    return fallbackBase + INACTIVITY_LIMIT_MS
  }

  fun evaluateMillis(
    isOpen: Boolean,
    expiresAtMs: Long?,
    nowMs: Long = System.currentTimeMillis(),
  ): ExpirationState {
    if (!isOpen || expiresAtMs == null) return ExpirationState.Inactive
    val remainingMs = expiresAtMs - nowMs
    if (remainingMs <= 0L) {
      return ExpirationState.Expired(expiresAtMs)
    }
    val daysRemaining = ceil(remainingMs.toDouble() / DAY_MS.toDouble()).toInt().coerceAtLeast(1)
    return if (remainingMs <= WARNING_LEAD_MS) {
      ExpirationState.ExpiringSoon(daysRemaining = daysRemaining, expiresAtMs = expiresAtMs)
    } else {
      ExpirationState.Active(daysRemaining = daysRemaining, expiresAtMs = expiresAtMs)
    }
  }

  fun evaluatePost(post: PetPost, nowMs: Long = System.currentTimeMillis()): ExpirationState {
    val expiresAtMs = effectiveExpiresAtMs(post.expiresAt, post.updatedAt, post.createdAt)
    return evaluateMillis(isOpen = post.status == "active", expiresAtMs = expiresAtMs, nowMs = nowMs)
  }

  fun evaluateAdoption(
    adoption: AdoptionPost,
    nowMs: Long = System.currentTimeMillis(),
  ): ExpirationState {
    val expiresAtMs = effectiveExpiresAtMs(adoption.expiresAt, adoption.updatedAt, adoption.createdAt)
    return evaluateMillis(
      isOpen = adoption.status == "available",
      expiresAtMs = expiresAtMs,
      nowMs = nowMs,
    )
  }

  fun formatCountdownLabel(daysRemaining: Int): String {
    return when {
      daysRemaining <= 0 -> "Vence hoy"
      daysRemaining == 1 -> "Vence en 1 día"
      else -> "Vence en $daysRemaining días"
    }
  }

  private fun timestampFromMillis(epochMs: Long): Timestamp {
    val seconds = epochMs / 1000L
    val nanos = ((epochMs % 1000L) * 1_000_000L).toInt().coerceAtLeast(0)
    return Timestamp(seconds, nanos)
  }
}
