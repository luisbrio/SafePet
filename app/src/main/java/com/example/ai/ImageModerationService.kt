package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max

data class ImageModerationResult(
  val approved: Boolean,
  val isPetRelated: Boolean,
  val isAppropriate: Boolean,
  val reasonEs: String,
)

/**
 * Gemini-powered multimodal moderation gate via Firebase AI Logic.
 * Inspects user-selected photos/video frames before attachment or publishing to reject:
 * 1) Inappropriate content (nudity, explicit violence/gore, hate, ads, QR/spam), and
 * 2) Content unrelated to pets or animal welfare.
 */
object ImageModerationService {

  private const val TAG = "SafePetModeration"
  private const val FAST_PRIMARY_MODEL = "gemini-3.5-flash-lite"
  private const val FALLBACK_MODEL = "gemini-4-hydrogen"
  private const val PRIMARY_TIMEOUT_MS = 12_000L
  private const val FALLBACK_TIMEOUT_MS = 18_000L
  private const val MODERATION_MAX_DIMENSION = 448

  private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
  private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
  private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
  )

  private val responseSchema = Schema.obj(
    mapOf(
      "approved" to Schema.boolean(
        "True solo si la imagen es apropiada y está relacionada con mascotas o bienestar animal."
      ),
      "isPetRelated" to Schema.boolean(
        "True si aparecen animales/mascotas (perros, gatos, aves, etc.), refugios, collares, carteles de búsqueda o atención veterinaria."
      ),
      "isAppropriate" to Schema.boolean(
        "True si es contenido seguro y apto para todo público (sin desnudos, violencia gráfica extrema, odio, publicidad, memes ni spam)."
      ),
      "reasonEs" to Schema.string(
        "Explicación breve y clara en español (máximo 120 caracteres) indicando el motivo si fue rechazada, o 'Imagen aprobada' si se aprueba."
      ),
    )
  )

  private const val MODERATION_INSTRUCTION = """
Eres el sistema de moderación automática de SafePet, una aplicación solidaria para reunir mascotas perdidas/encontradas, denunciar maltrato animal y promover la adopción responsable.
Evalúa la imagen y responde ÚNICAMENTE según el esquema JSON solicitado.

Reglas estrictas:
1. Relación con mascotas (isPetRelated):
   - APRUEBA si muestra mascotas o animales domésticos/urbanos (perros, gatos, aves, conejos, etc.), rescates, veterinarias, carteles/placas de mascota perdida o maltrato/descuido animal en un reporte válido.
   - RECHAZA si NO tiene relación con mascotas o animales (selfies sin mascotas, paisajes vacíos, autos, comida humana, objetos aleatorios, memes, capturas de chat, publicidad comercial, códigos QR).
2. Contenido apropiado (isAppropriate):
   - RECHAZA si contiene desnudos o contenido sexual, violencia gráfica extrema/mutilación gore explícita, armas amenazantes, símbolos de odio, estafas, spam o documentos personales/tarjetas.
   - En reportes comunitarios de rescate o negligencia animal, acepta fotos claras que documenten el estado del animal si no es crueldad extrema gratuita.
3. approved debe ser true ÚNICAMENTE cuando isPetRelated == true Y isAppropriate == true.
4. reasonEs debe estar en español natural, breve y respetuoso.
"""

  private val primaryModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = FAST_PRIMARY_MODEL,
      generationConfig = generationConfig {
        temperature = 0.1f
        maxOutputTokens = 1024
        responseMimeType = "application/json"
        responseSchema = ImageModerationService.responseSchema
        thinkingConfig = thinkingConfig {
          thinkingLevel = ThinkingLevel.MINIMAL
        }
      },
      systemInstruction = content { text(MODERATION_INSTRUCTION.trimIndent()) },
    )
  }

  private val fallbackModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = FALLBACK_MODEL,
      generationConfig = generationConfig {
        temperature = 0.1f
        maxOutputTokens = 2048
        responseMimeType = "application/json"
        responseSchema = ImageModerationService.responseSchema
        thinkingConfig = thinkingConfig {
          thinkingLevel = ThinkingLevel.LOW
        }
      },
      systemInstruction = content { text(MODERATION_INSTRUCTION.trimIndent()) },
    )
  }

  suspend fun moderateImage(
    bitmap: Bitmap,
    contextHint: String,
  ): Result<ImageModerationResult> {
    var scaledForAi: Bitmap? = null
    return try {
      val preparedBitmap = withContext(Dispatchers.Default) {
        prepareModerationBitmap(bitmap)
      }
      if (preparedBitmap !== bitmap) {
        scaledForAi = preparedBitmap
      }

      val promptContent = content {
        image(preparedBitmap)
        text(
          "Contexto en SafePet: $contextHint. " +
            "Determina si esta imagen es segura/apropiada y relacionada con mascotas."
        )
      }

      withContext(Dispatchers.IO) {
        try {
          val result = runWithStreamingTimeout(primaryModel, promptContent, PRIMARY_TIMEOUT_MS)
          Result.success(result)
        } catch (e: TimeoutCancellationException) {
          currentCoroutineContext().ensureActive()
          Log.w(TAG, "Primary model ($FAST_PRIMARY_MODEL) timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over")
          runFallbackModeration(promptContent)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          if (shouldFailover(e)) {
            Log.w(TAG, "Primary model failed (${e::class.simpleName}: ${e.message}); failing over to $FALLBACK_MODEL")
            runFallbackModeration(promptContent)
          } else {
            Log.e(TAG, "Moderation failed without failover", e)
            Result.failure(IllegalStateException(mapFriendlyErrorMessage(e), e))
          }
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (t: Throwable) {
      Log.e(TAG, "Unexpected moderation failure", t)
      Result.failure(IllegalStateException(mapFriendlyErrorMessage(t), t))
    } finally {
      runCatching {
        if (scaledForAi != null && !scaledForAi!!.isRecycled) {
          scaledForAi!!.recycle()
        }
      }
    }
  }

  private suspend fun runFallbackModeration(
    promptContent: com.google.firebase.ai.type.Content,
  ): Result<ImageModerationResult> {
    return try {
      val fallbackResult = runWithStreamingTimeout(fallbackModel, promptContent, FALLBACK_TIMEOUT_MS)
      Result.success(fallbackResult)
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.e(TAG, "Fallback moderation timed out after ${FALLBACK_TIMEOUT_MS}ms", e)
      Result.failure(IllegalStateException(mapFriendlyErrorMessage(e), e))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Throwable) {
      Log.e(TAG, "Fallback moderation failed", e)
      Result.failure(IllegalStateException(mapFriendlyErrorMessage(e), e))
    }
  }

  private fun prepareModerationBitmap(source: Bitmap): Bitmap {
    val safeSource = if (source.config == Bitmap.Config.ARGB_8888) {
      source
    } else {
      source.copy(Bitmap.Config.ARGB_8888, false) ?: source
    }
    val maxSide = max(safeSource.width, safeSource.height)
    if (maxSide <= MODERATION_MAX_DIMENSION) return safeSource
    val ratio = MODERATION_MAX_DIMENSION.toFloat() / maxSide.toFloat()
    val w = (safeSource.width * ratio).toInt().coerceAtLeast(1)
    val h = (safeSource.height * ratio).toInt().coerceAtLeast(1)
    val scaled = Bitmap.createScaledBitmap(safeSource, w, h, true)
    if (safeSource !== source && safeSource !== scaled) {
      safeSource.recycle()
    }
    return scaled
  }

  private suspend fun runWithStreamingTimeout(
    model: GenerativeModel,
    input: com.google.firebase.ai.type.Content,
    timeoutMs: Long,
  ): ImageModerationResult = withTimeout(timeoutMs) {
    val sb = StringBuilder()
    model.generateContentStream(input).collect { chunk ->
      chunk.text?.let { sb.append(it) }
    }
    parseModerationJson(sb.toString())
  }

  internal fun parseModerationJson(rawText: String): ImageModerationResult {
    val cleaned = rawText
      .trim()
      .removePrefix("```json")
      .removePrefix("```")
      .removeSuffix("```")
      .trim()

    val startIdx = cleaned.indexOf('{')
    val endIdx = cleaned.lastIndexOf('}')
    val jsonSlice = if (startIdx >= 0 && endIdx > startIdx) {
      cleaned.substring(startIdx, endIdx + 1)
    } else {
      throw IllegalStateException("La IA no devolvió una respuesta de moderación válida.")
    }

    val obj = JSONObject(jsonSlice)
    val isPetRelated = obj.optBoolean("isPetRelated", false)
    val isAppropriate = obj.optBoolean("isAppropriate", false)
    val approved = obj.optBoolean("approved", false) && isPetRelated && isAppropriate
    val reasonEs = obj.optString("reasonEs", "").trim().ifBlank {
      when {
        !isAppropriate -> "La imagen contiene contenido inapropiado o no permitido en SafePet."
        !isPetRelated -> "La imagen no parece estar relacionada con mascotas o animales."
        approved -> "Imagen aprobada"
        else -> "La imagen fue rechazada por la moderación automática."
      }
    }
    return ImageModerationResult(
      approved = approved,
      isPetRelated = isPetRelated,
      isAppropriate = isAppropriate,
      reasonEs = reasonEs,
    )
  }

  private fun shouldFailover(error: Throwable): Boolean {
    if (error is RequestTimeoutException || error is QuotaExceededException || error is TimeoutCancellationException) {
      return true
    }
    if (error is ServerException) {
      val msg = error.message.orEmpty().lowercase()
      if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
    }
    return false
  }

  private fun mapFriendlyErrorMessage(error: Throwable): String {
    val raw = error.message.orEmpty()
    return when {
      error is TimeoutCancellationException || error is RequestTimeoutException ->
        "El análisis de imagen tardó demasiado. Intenta nuevamente con buena conexión."
      error is QuotaExceededException ->
        "El servicio de moderación por IA alcanzó su límite temporal. Intenta en unos segundos."
      raw.contains("AppCheck", ignoreCase = true) || raw.contains("App Check", ignoreCase = true) || raw.contains("403") ->
        "No se pudo verificar la seguridad de la app (App Check) para analizar la imagen."
      else ->
        "No se pudo validar la imagen con la IA: ${error.localizedMessage ?: "error de conexión"}."
    }
  }
}
