package com.example.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.data.model.AnimalType
import com.example.data.model.PetPost
import com.example.data.model.PostCategory
import com.example.util.LocationHelper
import com.example.util.MediaHelper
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
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max

enum class MatchConfidence(val key: String, val labelEs: String) {
  HIGH("high", "Alta similitud"),
  MEDIUM("medium", "Similitud media"),
  LOW("low", "Baja similitud");

  companion object {
    fun fromKey(key: String): MatchConfidence =
      entries.firstOrNull { it.key.equals(key.trim(), ignoreCase = true) } ?: LOW
  }
}

data class SimilarCandidateInput(
  val post: PetPost,
  val distanceKm: Double,
)

data class ParsedSimilarityItem(
  val postId: String,
  val confidence: MatchConfidence,
  val score: Int,
  val reasonEs: String,
)

data class SimilarPetMatch(
  val post: PetPost,
  val confidence: MatchConfidence,
  val score: Int,
  val reasonEs: String,
  val distanceKm: Double,
)

data class SimilaritySearchOutcome(
  val matches: List<SimilarPetMatch>,
  val evaluatedCandidateCount: Int,
)

/**
 * Gemini multimodal visual comparison engine via Firebase AI Logic.
 * Compares a lost/found pet photo against nearby active opposite-category posts
 * (Lost <-> Found) to help owners and finders reconnect faster.
 */
object PetSimilarityService {

  private const val TAG = "SafePetSimilarity"
  private const val PRIMARY_MODEL = "gemini-4-hydrogen"
  private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
  private const val PRIMARY_TIMEOUT_MS = 25_000L
  private const val FALLBACK_TIMEOUT_MS = 35_000L

  internal const val COMPARE_MAX_DIMENSION = 384
  internal const val NEARBY_RADIUS_KM = 25.0
  internal const val EXPANDED_RADIUS_KM = 50.0
  internal const val MAX_CANDIDATES = 6
  internal const val MIN_RELEVANT_SCORE = 55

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

  private val similaritySchema = Schema.obj(
    properties = mapOf(
      "matches" to Schema.array(
        items = Schema.obj(
          properties = mapOf(
            "postId" to Schema.string(
              "ID exacto de la publicación candidata que coincide con la mascota de referencia."
            ),
            "confidence" to Schema.enumeration(
              values = listOf("high", "medium", "low"),
              description = "high si es muy probable que sea la misma mascota (mismo color, marcas, orejas, raza/tipo); medium si comparte varios rasgos compatibles; low si claramente no coincide.",
            ),
            "score" to Schema.integer(
              "Puntaje visual estimado entre 0 y 100."
            ),
            "reasonEs" to Schema.string(
              "Motivo breve en español (máx 115 caracteres) indicando los rasgos parecidos (pelaje, manchas, orejas, collar, contextura)."
            ),
          )
        ),
        description = "Lista ordenada de publicaciones candidatas evaluadas que presenten similitud visual relevante.",
      )
    )
  )

  private const val SIMILARITY_INSTRUCTION = """
Eres el asistente de reencuentro visual de SafePet en Chile.
Tu tarea es comparar una FOTO DE REFERENCIA de una mascota (perdida o encontrada) contra un conjunto limitado de FOTOS CANDIDATAS de la categoría opuesta.
Responde ÚNICAMENTE siguiendo el esquema JSON solicitado.

Criterios estrictos de comparación visual:
1. Compara pelaje y patrón de color (manchas en rostro, pecho, patas, lomo), tipo y caída de orejas, forma del hocico, tamaño aproximado, tipo de raza/mestizaje y señas visibles (collar, arnés, heridas).
2. No asumas coincidencia solo por ser ambos "perro" o "gato": si el color principal o patrón claramente difiere (por ejemplo negro sólido vs blanco completo, o raza totalmente distinta), clasifica como "low" con puntaje menor a 40 o no lo incluyas como relevante.
3. Si los ángulos o iluminación varían pero los colores, manchas y rasgos faciales/corporales son compatibles, evalúa con criterio solidario ("medium" entre 55 y 78; "high" entre 79 y 100).
4. Devuelve cada postId exactamente como fue entregado en el texto del candidato.
5. reasonEs debe ir en español natural, directo y sin mencionar puntajes numéricos (ej: "Pelaje café claro similar, orejas caídas y mancha blanca en el pecho").
"""

  private fun buildConfig(level: ThinkingLevel) = generationConfig {
    temperature = 0.15f
    maxOutputTokens = 4096
    responseMimeType = "application/json"
    responseSchema = similaritySchema
    thinkingConfig = thinkingConfig {
      thinkingLevel = level
    }
  }

  private val primaryModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = PRIMARY_MODEL,
      generationConfig = buildConfig(ThinkingLevel.LOW),
      systemInstruction = content { text(SIMILARITY_INSTRUCTION.trimIndent()) },
    )
  }

  private val fallbackModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = FALLBACK_MODEL,
      generationConfig = buildConfig(ThinkingLevel.MINIMAL),
      systemInstruction = content { text(SIMILARITY_INSTRUCTION.trimIndent()) },
    )
  }

  fun oppositeSearchCategory(category: PostCategory): PostCategory? = when (category) {
    PostCategory.LOST -> PostCategory.FOUND
    PostCategory.FOUND -> PostCategory.LOST
    PostCategory.ABUSE -> null
  }

  fun selectCandidatePosts(
    sourceCategory: PostCategory,
    sourceAnimalType: AnimalType,
    sourceLat: Double,
    sourceLng: Double,
    allPosts: List<PetPost>,
    excludePostId: String? = null,
    maxCandidates: Int = MAX_CANDIDATES,
  ): List<SimilarCandidateInput> {
    val targetCategory = oppositeSearchCategory(sourceCategory) ?: return emptyList()

    val eligible = allPosts.asSequence()
      .filter { candidate ->
        candidate.id.isNotBlank() &&
          candidate.id != excludePostId &&
          candidate.postCategory == targetCategory &&
          candidate.animalKind == sourceAnimalType &&
          candidate.status == "active" &&
          !candidate.isUnderReview &&
          !candidate.isMediaPurged &&
          candidate.mediaType != "none" &&
          hasVisualSource(candidate)
      }
      .map { candidate ->
        val dist = LocationHelper.distanceKm(
          sourceLat,
          sourceLng,
          candidate.latitude,
          candidate.longitude,
        )
        SimilarCandidateInput(post = candidate, distanceKm = dist)
      }
      .sortedWith(
        compareBy<SimilarCandidateInput> { it.distanceKm }
          .thenByDescending { it.post.createdAt?.toDate()?.time ?: 0L }
      )
      .toList()

    val nearby = eligible.filter { it.distanceKm <= NEARBY_RADIUS_KM }
    val pool = if (nearby.size >= 3) {
      nearby
    } else {
      eligible.filter { it.distanceKm <= EXPANDED_RADIUS_KM }
    }
    return pool.take(maxCandidates)
  }

  private fun hasVisualSource(post: PetPost): Boolean {
    return !post.thumbnailBase64.isNullOrBlank() ||
      !post.mediaBase64.isNullOrBlank() ||
      !post.thumbnailUrl.isNullOrBlank() ||
      !post.mediaUrl.isNullOrBlank()
  }

  suspend fun findSimilarPosts(
    queryBitmap: Bitmap,
    queryCategory: PostCategory,
    queryAnimalType: AnimalType,
    queryTitle: String,
    queryDescription: String,
    candidates: List<SimilarCandidateInput>,
  ): Result<SimilaritySearchOutcome> {
    if (oppositeSearchCategory(queryCategory) == null || candidates.isEmpty()) {
      return Result.success(
        SimilaritySearchOutcome(
          matches = emptyList(),
          evaluatedCandidateCount = 0,
        )
      )
    }

    val tempBitmapsToRecycle = mutableListOf<Bitmap>()
    return try {
      val preparedQuery = withContext(Dispatchers.Default) {
        prepareCompareBitmap(queryBitmap).also {
          if (it !== queryBitmap) tempBitmapsToRecycle.add(it)
        }
      }

      val loadedCandidates = withContext(Dispatchers.IO) {
        candidates.mapNotNull { candidateInput ->
          val rawBmp = decodeCandidateBitmap(candidateInput.post) ?: return@mapNotNull null
          val scaled = prepareCompareBitmap(rawBmp)
          if (scaled !== rawBmp) {
            rawBmp.recycle()
          }
          tempBitmapsToRecycle.add(scaled)
          candidateInput to scaled
        }
      }

      if (loadedCandidates.isEmpty()) {
        return Result.success(
          SimilaritySearchOutcome(
            matches = emptyList(),
            evaluatedCandidateCount = 0,
          )
        )
      }

      val promptContent = content {
        text(
          buildString {
            appendLine("MASCOTA DE REFERENCIA:")
            appendLine("- Categoría del aviso: ${queryCategory.labelEs}")
            appendLine("- Tipo de animal: ${queryAnimalType.labelEs}")
            if (queryTitle.isNotBlank()) appendLine("- Título: ${queryTitle.trim().take(100)}")
            if (queryDescription.isNotBlank()) {
              appendLine("- Descripción: ${queryDescription.trim().take(240)}")
            }
            appendLine("Analiza la foto de referencia adjunta y compárala con las ${loadedCandidates.size} publicaciones candidatas:")
          }
        )
        image(preparedQuery)

        loadedCandidates.forEachIndexed { index, (candInput, candBitmap) ->
          val post = candInput.post
          text(
            buildString {
              appendLine()
              appendLine("CANDIDATO ${index + 1}:")
              appendLine("- postId: \"${post.id}\"")
              appendLine("- Categoría: ${post.postCategory.labelEs}")
              appendLine("- Distancia aproximada: ${LocationHelper.formatDistance(candInput.distanceKm)}")
              appendLine("- Título: ${post.title.trim().take(100)}")
              if (post.description.isNotBlank()) {
                appendLine("- Detalles: ${post.description.trim().take(200)}")
              }
            }
          )
          image(candBitmap)
        }

        text("Devuelve únicamente las coincidencias relevantes (confidence high o medium) en el JSON.")
      }

      withContext(Dispatchers.IO) {
        val parsed = try {
          runStreamingWithTimeout(primaryModel, promptContent, PRIMARY_TIMEOUT_MS)
        } catch (e: TimeoutCancellationException) {
          currentCoroutineContext().ensureActive()
          Log.w(TAG, "Primary model ($PRIMARY_MODEL) timed out; falling back to $FALLBACK_MODEL")
          runStreamingWithTimeout(fallbackModel, promptContent, FALLBACK_TIMEOUT_MS)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          if (!shouldFailover(e)) throw e
          Log.w(TAG, "Primary model failed (${e::class.simpleName}); failing over to $FALLBACK_MODEL")
          runStreamingWithTimeout(fallbackModel, promptContent, FALLBACK_TIMEOUT_MS)
        }

        val candidateById = loadedCandidates.associate { it.first.post.id to it.first }
        val resolvedMatches = resolveMatches(parsed, candidateById)
        Result.success(
          SimilaritySearchOutcome(
            matches = resolvedMatches,
            evaluatedCandidateCount = loadedCandidates.size,
          )
        )
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Similarity comparison timed out after fallback", e)
      Result.failure(IllegalStateException(mapFriendlyErrorMessage(e), e))
    } catch (e: Throwable) {
      Log.e(TAG, "Similarity comparison failed", e)
      Result.failure(IllegalStateException(mapFriendlyErrorMessage(e), e))
    } finally {
      tempBitmapsToRecycle.forEach { bmp ->
        runCatching {
          if (!bmp.isRecycled) bmp.recycle()
        }
      }
    }
  }

  internal fun resolveMatches(
    parsedItems: List<ParsedSimilarityItem>,
    candidateById: Map<String, SimilarCandidateInput>,
  ): List<SimilarPetMatch> {
    val seenIds = HashSet<String>()
    return parsedItems.asSequence()
      .filter { item ->
        item.confidence != MatchConfidence.LOW &&
          item.score >= MIN_RELEVANT_SCORE &&
          seenIds.add(item.postId)
      }
      .mapNotNull { item ->
        val candidate = candidateById[item.postId] ?: return@mapNotNull null
        SimilarPetMatch(
          post = candidate.post,
          confidence = item.confidence,
          score = item.score,
          reasonEs = item.reasonEs,
          distanceKm = candidate.distanceKm,
        )
      }
      .sortedWith(
        compareByDescending<SimilarPetMatch> { it.confidence == MatchConfidence.HIGH }
          .thenByDescending { it.score }
          .thenBy { it.distanceKm }
      )
      .take(4)
      .toList()
  }

  private suspend fun runStreamingWithTimeout(
    model: GenerativeModel,
    input: Content,
    timeoutMs: Long,
  ): List<ParsedSimilarityItem> = withTimeout(timeoutMs) {
    val sb = StringBuilder()
    model.generateContentStream(input).collect { chunk ->
      chunk.text?.let { sb.append(it) }
    }
    parseSimilarityJson(sb.toString())
  }

  internal fun parseSimilarityJson(rawText: String): List<ParsedSimilarityItem> {
    val trimmed = rawText.trim()
    val startIdx = trimmed.indexOf('{')
    val endIdx = trimmed.lastIndexOf('}')
    val jsonSlice = if (startIdx >= 0 && endIdx > startIdx) {
      trimmed.substring(startIdx, endIdx + 1)
    } else {
      throw IllegalStateException("La IA no devolvió un resultado válido de comparación visual.")
    }

    val root = JSONObject(jsonSlice)
    val array = root.optJSONArray("matches") ?: return emptyList()
    val results = ArrayList<ParsedSimilarityItem>(array.length())
    for (i in 0 until array.length()) {
      val itemObj = array.optJSONObject(i) ?: continue
      val postId = itemObj.optString("postId", "").trim()
      if (postId.isEmpty()) continue
      val confidence = MatchConfidence.fromKey(itemObj.optString("confidence", "low"))
      val rawScore = itemObj.optInt("score", 0).coerceIn(0, 100)
      val reason = itemObj.optString("reasonEs", "").trim().ifBlank {
        "Rasgos visuales y coloración compatibles con tu aviso."
      }
      results.add(
        ParsedSimilarityItem(
          postId = postId,
          confidence = confidence,
          score = rawScore,
          reasonEs = reason,
        )
      )
    }
    return results
  }

  internal fun decodePostBitmap(post: PetPost): Bitmap? = decodeCandidateBitmap(post)

  private fun decodeCandidateBitmap(post: PetPost): Bitmap? {
    val inlineBase64 = when (post.mediaType) {
      "video" -> post.thumbnailBase64 ?: post.mediaBase64
      "image" -> post.thumbnailBase64 ?: post.mediaBase64
      else -> null
    }
    MediaHelper.decodeBase64Bitmap(inlineBase64)?.let { return it }

    val remoteUrl = (post.thumbnailUrl ?: post.mediaUrl)?.trim().orEmpty()
    if (remoteUrl.startsWith("https://", ignoreCase = true)) {
      return downloadHttpsBitmap(remoteUrl)
    }
    return null
  }

  private fun downloadHttpsBitmap(urlString: String): Bitmap? {
    return runCatching {
      val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
        connectTimeout = 5_000
        readTimeout = 5_000
        instanceFollowRedirects = false
      }
      try {
        if (conn.responseCode in 200..299) {
          conn.inputStream.use { stream ->
            BitmapFactory.decodeStream(stream)
          }
        } else {
          null
        }
      } finally {
        conn.disconnect()
      }
    }.getOrNull()
  }

  private fun prepareCompareBitmap(source: Bitmap): Bitmap {
    val safeSource = if (source.config == Bitmap.Config.ARGB_8888) {
      source
    } else {
      source.copy(Bitmap.Config.ARGB_8888, false) ?: source
    }
    val maxSide = max(safeSource.width, safeSource.height)
    if (maxSide <= COMPARE_MAX_DIMENSION) return safeSource
    val ratio = COMPARE_MAX_DIMENSION.toFloat() / maxSide.toFloat()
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
        "La comparación visual con IA tardó demasiado. Intenta reintentar con mejor conexión."
      error is QuotaExceededException ->
        "El servicio de IA alcanzó su límite temporal. Intenta nuevamente en unos segundos."
      raw.contains("AppCheck", ignoreCase = true) ||
        raw.contains("App Check", ignoreCase = true) ||
        raw.contains("403") ->
        "No se pudo verificar la seguridad de la app (App Check) para comparar publicaciones."
      else ->
        "No se pudo comparar las fotos con IA: ${error.localizedMessage ?: "error de conexión"}."
    }
  }
}
