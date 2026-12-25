package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AnimalType
import com.example.data.model.PostCategory
import com.example.util.GeoPointData
import com.example.util.PreparedMedia
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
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
import kotlin.math.roundToInt

data class NormalizedPhotoBox(
  val labelEs: String,
  val yMin: Int,
  val xMin: Int,
  val yMax: Int,
  val xMax: Int,
)

data class PixelCropRect(
  val left: Int,
  val top: Int,
  val width: Int,
  val height: Int,
)

data class CroppedPosterPhoto(
  val id: String,
  val labelEs: String,
  val bitmap: Bitmap,
  val isFullPoster: Boolean = false,
)

data class ParsedPosterData(
  val isPetPoster: Boolean,
  val rejectionReasonEs: String,
  val category: PostCategory,
  val animalType: AnimalType,
  val petName: String,
  val suggestedTitle: String,
  val descriptionBody: String,
  val locationText: String,
  val contactPhones: List<String>,
  val rewardMentioned: Boolean,
  val photoBoxes: List<NormalizedPhotoBox>,
)

data class PosterScanResult(
  val parsed: ParsedPosterData,
  val crops: List<CroppedPosterPhoto>,
)

data class ScannedPostDraft(
  val category: PostCategory,
  val animalType: AnimalType,
  val title: String,
  val description: String,
  val locationGeo: GeoPointData?,
  val isManualLocation: Boolean,
  val media: PreparedMedia.Image,
)

/**
 * Gemini multimodal poster OCR & pet photo extractor via Firebase AI Logic.
 * Reads real-world street posters (even wrinkled, curved, or multi-photo collages),
 * extracts structured Spanish fields (separating contact phones for privacy review),
 * and returns normalized bounding boxes for cropping each pet photograph locally.
 */
object PosterScannerService {

  private const val TAG = "SafePetPosterScan"
  private const val PRIMARY_MODEL = "gemini-4-hydrogen"
  private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
  private const val PRIMARY_TIMEOUT_MS = 25_000L
  private const val FALLBACK_TIMEOUT_MS = 35_000L
  private const val AI_INPUT_MAX_DIMENSION = 1024
  private const val MAX_CROPS = 6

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

  private val posterSchema = Schema.obj(
    properties = mapOf(
      "isPetPoster" to Schema.boolean(
        "True si la imagen muestra un cartel, afiche o aviso de mascota perdida o encontrada."
      ),
      "rejectionReasonEs" to Schema.string(
        "Si isPetPoster es false, motivo breve en español; si es true, cadena vacía."
      ),
      "category" to Schema.enumeration(
        values = listOf("lost", "found"),
        description = "lost si busca una mascota perdida (ej: SE BUSCA, PERDIDO); found si avisa mascota encontrada.",
      ),
      "animalType" to Schema.enumeration(
        values = listOf("dog", "cat", "bird", "other"),
        description = "Tipo de animal mostrado en el cartel.",
      ),
      "petName" to Schema.string(
        "Nombre de la mascota si aparece en el cartel; vacío si no se menciona."
      ),
      "suggestedTitle" to Schema.string(
        "Título claro en español (máx 90 caracteres), ej: 'Kai — Perro perdido' o 'Gatita blanca perdida'."
      ),
      "descriptionBody" to Schema.string(
        "Descripción clara en español con sexo, color, raza/rasgos, señas particulares y sector mencionado. NO incluyas números de teléfono ni correos aquí."
      ),
      "locationText" to Schema.string(
        "Dirección, calle, sector o ciudad donde se perdió o vio la mascota. Vacío si no figura."
      ),
      "contactPhones" to Schema.array(
        items = Schema.string(),
        description = "Lista de teléfonos o WhatsApp tal como aparecen en el cartel, sin duplicados.",
      ),
      "rewardMentioned" to Schema.boolean(
        "True si el cartel indica que se ofrece recompensa."
      ),
      "photoBoxes" to Schema.array(
        items = Schema.obj(
          properties = mapOf(
            "labelEs" to Schema.string(
              "Etiqueta breve de esa foto (ej: 'Foto 1', 'De frente', 'Sentado')."
            ),
            "yMin" to Schema.integer("Coordenada vertical superior normalizada entre 0 y 1000."),
            "xMin" to Schema.integer("Coordenada horizontal izquierda normalizada entre 0 y 1000."),
            "yMax" to Schema.integer("Coordenada vertical inferior normalizada entre 0 y 1000."),
            "xMax" to Schema.integer("Coordenada horizontal derecha normalizada entre 0 y 1000."),
          )
        ),
        description = "Coordenadas [yMin, xMin, yMax, xMax] de CADA foto individual de la mascota dentro del cartel (si hay un collage de 4 fotos, devuelve 4 cajas distintas ajustadas a cada foto sin incluir el texto principal del cartel).",
      ),
    ),
  )

  private const val SCANNER_INSTRUCTION = """
Eres el escáner inteligente de carteles de mascotas de SafePet (Chile).
Analiza la fotografía de un cartel físico (puede estar pegado en un poste, arrugado, inclinado o con varias fotos en collage) y responde ÚNICAMENTE según el esquema JSON solicitado.

Reglas estrictas:
1. Valida primero que sea un cartel o aviso de mascota perdida/encontrada (isPetPoster). Si no lo es, explica brevemente en rejectionReasonEs.
2. Lee TODO el texto visible aunque esté curvado o con cinta adhesiva (nombre, especie, sexo, colores, señas particulares, dirección/sector/ciudad, teléfonos, si ofrece recompensa).
3. Separa los números telefónicos en contactPhones. NO pongas números telefónicos ni datos bancarios dentro de descriptionBody.
4. Detecta CADA fotografía individual de la mascota dentro del cartel en photoBoxes usando coordenadas enteras normalizadas 0..1000 ([yMin, xMin, yMax, xMax]):
   - Si el cartel tiene un collage (por ejemplo 2x2 con 4 fotos distintas del animal), devuelve 4 cajas separadas — una por cada foto individual, lo más ajustada posible al borde de cada recuadro fotográfico.
   - NO devuelvas una sola caja cubriendo el cartel completo con el título rojo y el texto inferior.
   - Ordena las fotos de izquierda a derecha y de arriba hacia abajo (Foto 1, Foto 2, ...).
5. Redacta en español natural y claro, sin inventar información que no esté en el cartel.
"""

  private fun buildConfig(level: ThinkingLevel) = generationConfig {
    temperature = 0.1f
    maxOutputTokens = 4096
    responseMimeType = "application/json"
    responseSchema = posterSchema
    thinkingConfig = thinkingConfig {
      thinkingLevel = level
    }
  }

  private val primaryModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = PRIMARY_MODEL,
      generationConfig = buildConfig(ThinkingLevel.LOW),
      systemInstruction = content { text(SCANNER_INSTRUCTION.trimIndent()) },
    )
  }

  private val fallbackModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = FALLBACK_MODEL,
      generationConfig = buildConfig(ThinkingLevel.MINIMAL),
      systemInstruction = content { text(SCANNER_INSTRUCTION.trimIndent()) },
    )
  }

  suspend fun scanPoster(fullPosterBitmap: Bitmap): Result<PosterScanResult> {
    var aiInputBitmap: Bitmap? = null
    return try {
      val preparedInput = withContext(Dispatchers.Default) {
        prepareAiBitmap(fullPosterBitmap).also {
          if (it !== fullPosterBitmap) aiInputBitmap = it
        }
      }

      val promptContent = content {
        image(preparedInput)
        text(
          "Extrae los datos de este cartel de mascota y devuelve las cajas individuales " +
            "de cada fotografía de la mascota en coordenadas 0..1000."
        )
      }

      val parsed = withContext(Dispatchers.IO) {
        try {
          runStreamingWithTimeout(primaryModel, promptContent, PRIMARY_TIMEOUT_MS)
        } catch (e: TimeoutCancellationException) {
          currentCoroutineContext().ensureActive()
          Log.w(TAG, "Primary model ($PRIMARY_MODEL) timed out; falling back to $FALLBACK_MODEL")
          runStreamingWithTimeout(fallbackModel, promptContent, FALLBACK_TIMEOUT_MS)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          if (!shouldFailover(e)) throw e
          Log.w(TAG, "Primary model hit transient error (${e::class.simpleName}); failing over")
          runStreamingWithTimeout(fallbackModel, promptContent, FALLBACK_TIMEOUT_MS)
        }
      }

      if (!parsed.isPetPoster) {
        val reason = parsed.rejectionReasonEs.ifBlank {
          "La foto no parece corresponder a un cartel de mascota perdida o encontrada."
        }
        return Result.failure(IllegalArgumentException(reason))
      }

      val crops = withContext(Dispatchers.Default) {
        buildCroppedCandidates(fullPosterBitmap, parsed.photoBoxes)
      }

      Result.success(PosterScanResult(parsed = parsed, crops = crops))
    } catch (e: CancellationException) {
      throw e
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Poster scan timed out after fallback", e)
      Result.failure(IllegalStateException(mapFriendlyErrorMessage(e), e))
    } catch (e: Throwable) {
      Log.e(TAG, "Poster scan failed", e)
      Result.failure(IllegalStateException(mapFriendlyErrorMessage(e), e))
    } finally {
      runCatching {
        if (aiInputBitmap != null && !aiInputBitmap!!.isRecycled) {
          aiInputBitmap!!.recycle()
        }
      }
    }
  }

  private suspend fun runStreamingWithTimeout(
    model: GenerativeModel,
    input: Content,
    timeoutMs: Long,
  ): ParsedPosterData = withTimeout(timeoutMs) {
    val sb = StringBuilder()
    model.generateContentStream(input).collect { chunk ->
      chunk.text?.let { sb.append(it) }
    }
    parsePosterJson(sb.toString())
  }

  internal fun parsePosterJson(rawText: String): ParsedPosterData {
    val trimmed = rawText.trim()
    val startIdx = trimmed.indexOf('{')
    val endIdx = trimmed.lastIndexOf('}')
    val jsonSlice = if (startIdx >= 0 && endIdx > startIdx) {
      trimmed.substring(startIdx, endIdx + 1)
    } else {
      throw IllegalStateException("La IA no devolvió datos válidos al leer el cartel.")
    }

    val obj = JSONObject(jsonSlice)
    val isPetPoster = obj.optBoolean("isPetPoster", false)
    val rejectionReasonEs = obj.optString("rejectionReasonEs", "").trim()
    val categoryKey = obj.optString("category", "lost").trim().lowercase()
    val category = if (categoryKey == "found") PostCategory.FOUND else PostCategory.LOST
    val animalType = AnimalType.fromKey(obj.optString("animalType", "dog").trim().lowercase())
    val petName = obj.optString("petName", "").trim().take(40)
    val rawTitle = obj.optString("suggestedTitle", "").trim()
    val suggestedTitle = rawTitle.ifBlank {
      val catText = if (category == PostCategory.LOST) "perdido/a" else "encontrado/a"
      if (petName.isNotBlank()) "$petName — ${animalType.labelEs} $catText"
      else "${animalType.labelEs} $catText"
    }.take(100)
    val descriptionBody = obj.optString("descriptionBody", "").trim().take(800)
    val locationText = obj.optString("locationText", "").trim().take(160)
    val rewardMentioned = obj.optBoolean("rewardMentioned", false)

    val phonesArr = obj.optJSONArray("contactPhones")
    val contactPhones = buildList {
      if (phonesArr != null) {
        val seen = HashSet<String>()
        for (i in 0 until phonesArr.length()) {
          val p = phonesArr.optString(i, "").trim()
          val normalizedKey = p.replace(Regex("[\\s\\-()]"), "")
          if (p.isNotEmpty() && seen.add(normalizedKey)) {
            add(p)
          }
        }
      }
    }.take(4)

    val boxesArr = obj.optJSONArray("photoBoxes")
    val photoBoxes = buildList {
      if (boxesArr != null) {
        for (i in 0 until boxesArr.length()) {
          val b = boxesArr.optJSONObject(i) ?: continue
          val yMin = b.optInt("yMin", -1)
          val xMin = b.optInt("xMin", -1)
          val yMax = b.optInt("yMax", -1)
          val xMax = b.optInt("xMax", -1)
          if (yMin < 0 || xMin < 0 || yMax <= yMin || xMax <= xMin) continue
          val label = b.optString("labelEs", "").trim().ifBlank { "Foto ${size + 1}" }
          add(
            NormalizedPhotoBox(
              labelEs = label.take(24),
              yMin = yMin.coerceIn(0, 1000),
              xMin = xMin.coerceIn(0, 1000),
              yMax = yMax.coerceIn(0, 1000),
              xMax = xMax.coerceIn(0, 1000),
            )
          )
        }
      }
    }.take(MAX_CROPS)

    return ParsedPosterData(
      isPetPoster = isPetPoster,
      rejectionReasonEs = rejectionReasonEs,
      category = category,
      animalType = animalType,
      petName = petName,
      suggestedTitle = suggestedTitle,
      descriptionBody = descriptionBody,
      locationText = locationText,
      contactPhones = contactPhones,
      rewardMentioned = rewardMentioned,
      photoBoxes = photoBoxes,
    )
  }

  internal fun sanitizeAndComputeCropRect(
    box: NormalizedPhotoBox,
    imageWidth: Int,
    imageHeight: Int,
  ): PixelCropRect? {
    if (imageWidth < 64 || imageHeight < 64) return null

    val x0 = minOf(box.xMin, box.xMax).coerceIn(0, 1000)
    val x1 = maxOf(box.xMin, box.xMax).coerceIn(0, 1000)
    val y0 = minOf(box.yMin, box.yMax).coerceIn(0, 1000)
    val y1 = maxOf(box.yMin, box.yMax).coerceIn(0, 1000)

    val normW = x1 - x0
    val normH = y1 - y0
    // Reject degenerate slivers or boxes spanning virtually the entire poster
    if (normW < 70 || normH < 70) return null
    if (normW >= 960 && normH >= 960) return null

    val left = ((x0 / 1000f) * imageWidth).roundToInt().coerceIn(0, imageWidth - 1)
    val top = ((y0 / 1000f) * imageHeight).roundToInt().coerceIn(0, imageHeight - 1)
    val right = ((x1 / 1000f) * imageWidth).roundToInt().coerceIn(left + 1, imageWidth)
    val bottom = ((y1 / 1000f) * imageHeight).roundToInt().coerceIn(top + 1, imageHeight)

    val cropW = right - left
    val cropH = bottom - top
    if (cropW < 48 || cropH < 48) return null
    return PixelCropRect(left = left, top = top, width = cropW, height = cropH)
  }

  private fun buildCroppedCandidates(
    fullPoster: Bitmap,
    boxes: List<NormalizedPhotoBox>,
  ): List<CroppedPosterPhoto> {
    val crops = mutableListOf<CroppedPosterPhoto>()
    boxes.forEachIndexed { idx, box ->
      val rect = sanitizeAndComputeCropRect(box, fullPoster.width, fullPoster.height)
        ?: return@forEachIndexed
      val cropped = runCatching {
        Bitmap.createBitmap(fullPoster, rect.left, rect.top, rect.width, rect.height)
      }.getOrNull() ?: return@forEachIndexed
      crops.add(
        CroppedPosterPhoto(
          id = "crop_$idx",
          labelEs = box.labelEs.ifBlank { "Foto ${crops.size + 1}" },
          bitmap = cropped,
          isFullPoster = false,
        )
      )
    }

    val fullCopy = fullPoster.copy(Bitmap.Config.ARGB_8888, false) ?: fullPoster
    crops.add(
      CroppedPosterPhoto(
        id = "full_poster",
        labelEs = "Cartel completo",
        bitmap = fullCopy,
        isFullPoster = true,
      )
    )
    return crops
  }

  internal fun buildDraftDescription(
    descriptionBody: String,
    rewardMentioned: Boolean,
    includePhones: Boolean,
    phonesText: String,
    locationText: String,
    maxLength: Int = 1000,
  ): String {
    return buildString {
      val body = descriptionBody.trim()
      if (body.isNotEmpty()) append(body)

      val cleanLoc = locationText.trim()
      if (cleanLoc.isNotEmpty() && !body.contains(cleanLoc, ignoreCase = true)) {
        if (isNotEmpty()) append("\n")
        append("Lugar indicado en el cartel: $cleanLoc")
      }

      if (rewardMentioned && !body.contains("recompensa", ignoreCase = true)) {
        if (isNotEmpty()) append("\n")
        append("Se ofrece recompensa según el cartel.")
      }

      val cleanPhones = phonesText.trim()
      if (includePhones && cleanPhones.isNotEmpty()) {
        if (isNotEmpty()) append("\n")
        append("Contacto del cartel: $cleanPhones")
      }

      if (isNotEmpty()) append("\n")
      append("(Publicación creada al escanear un cartel callejero)")
    }.take(maxLength)
  }

  private fun prepareAiBitmap(source: Bitmap): Bitmap {
    val safeSource = if (source.config == Bitmap.Config.ARGB_8888) {
      source
    } else {
      source.copy(Bitmap.Config.ARGB_8888, false) ?: source
    }
    val maxSide = max(safeSource.width, safeSource.height)
    if (maxSide <= AI_INPUT_MAX_DIMENSION) return safeSource
    val ratio = AI_INPUT_MAX_DIMENSION.toFloat() / maxSide.toFloat()
    val w = (safeSource.width * ratio).toInt().coerceAtLeast(1)
    val h = (safeSource.height * ratio).toInt().coerceAtLeast(1)
    val scaled = Bitmap.createScaledBitmap(safeSource, w, h, true)
    if (safeSource !== source && safeSource !== scaled) {
      safeSource.recycle()
    }
    return scaled
  }

  private fun shouldFailover(error: Throwable): Boolean {
    if (error is RequestTimeoutException ||
      error is QuotaExceededException ||
      error is TimeoutCancellationException
    ) {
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
        "La lectura del cartel tardó demasiado. Intenta nuevamente con buena conexión."
      error is QuotaExceededException ->
        "El servicio de IA alcanzó su límite temporal. Intenta en unos segundos."
      raw.contains("AppCheck", ignoreCase = true) ||
        raw.contains("App Check", ignoreCase = true) ||
        raw.contains("403") ->
        "No se pudo verificar la seguridad de la app (App Check) para escanear el cartel."
      else ->
        "No se pudo leer el cartel con la IA: ${error.localizedMessage ?: "error de conexión"}."
    }
  }
}
