package com.example.util

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume

data class VideoOptimizationSpec(
  val maxDurationMs: Long,
  val shortSidePx: Int,
  val videoBitrateBps: Int,
  val removeAudio: Boolean,
  val maxOutputBytes: Int,
)

data class VideoOptimizationResult(
  val bytes: ByteArray,
  val durationSec: Int,
)

/**
 * Recorta y recomprime videos en el dispositivo usando Jetpack Media3 Transformer
 * para que quepan cómodamente en el presupuesto de almacenamiento en la nube.
 */
@UnstableApi
object VideoOptimizer {

  private const val TAG = "SafePetVideoOptimizer"
  private const val TRANSFORM_TIMEOUT_MS = 45_000L

  private val PRIMARY_SPEC = VideoOptimizationSpec(
    maxDurationMs = 6_000L,
    shortSidePx = 360,
    videoBitrateBps = 480_000,
    removeAudio = false,
    maxOutputBytes = MediaHelper.MAX_VIDEO_BYTES,
  )

  private val COMPACT_FALLBACK_SPEC = VideoOptimizationSpec(
    maxDurationMs = 4_000L,
    shortSidePx = 288,
    videoBitrateBps = 380_000,
    removeAudio = true,
    maxOutputBytes = MediaHelper.MAX_VIDEO_BYTES,
  )

  suspend fun optimizeForUpload(
    context: Context,
    sourceUri: Uri,
    sourceDurationMs: Long,
  ): VideoOptimizationResult? {
    val firstAttempt = runSingleAttempt(context, sourceUri, sourceDurationMs, PRIMARY_SPEC)
    if (firstAttempt != null) return firstAttempt

    return runSingleAttempt(context, sourceUri, sourceDurationMs, COMPACT_FALLBACK_SPEC)
  }

  private suspend fun runSingleAttempt(
    context: Context,
    sourceUri: Uri,
    sourceDurationMs: Long,
    spec: VideoOptimizationSpec,
  ): VideoOptimizationResult? {
    val appContext = context.applicationContext
    val cacheRoot = appContext.cacheDir.canonicalFile
    val outputFile = File(cacheRoot, "safepet_opt_${UUID.randomUUID()}.mp4").canonicalFile
    if (outputFile.parentFile != cacheRoot) return null

    val effectiveDurationMs = if (sourceDurationMs > 0L) {
      minOf(sourceDurationMs, spec.maxDurationMs)
    } else {
      spec.maxDurationMs
    }

    return try {
      val completed = withTimeoutOrNull(TRANSFORM_TIMEOUT_MS) {
        withContext(Dispatchers.Main.immediate) {
          transcodeOnMain(appContext, sourceUri, outputFile, effectiveDurationMs, spec)
        }
      } ?: false

      if (completed && outputFile.exists() && outputFile.length() in 1..spec.maxOutputBytes.toLong()) {
        val bytes = withContext(Dispatchers.IO) { outputFile.readBytes() }
        val durationSec = ((effectiveDurationMs + 500L) / 1000L).toInt().coerceAtLeast(1)
        VideoOptimizationResult(bytes = bytes, durationSec = durationSec)
      } else {
        null
      }
    } catch (e: Exception) {
      if (e is kotlinx.coroutines.CancellationException) throw e
      if (BuildConfig.DEBUG) {
        Log.w(TAG, "Video optimization attempt failed: ${e.message}", e)
      }
      null
    } finally {
      runCatching { if (outputFile.exists()) outputFile.delete() }
    }
  }

  private suspend fun transcodeOnMain(
    context: Context,
    sourceUri: Uri,
    outputFile: File,
    endPositionMs: Long,
    spec: VideoOptimizationSpec,
  ): Boolean = suspendCancellableCoroutine { continuation ->
    val mediaItem = MediaItem.Builder()
      .setUri(sourceUri)
      .setClippingConfiguration(
        MediaItem.ClippingConfiguration.Builder()
          .setStartPositionMs(0L)
          .setEndPositionMs(endPositionMs)
          .build(),
      )
      .build()

    val editedItem = EditedMediaItem.Builder(mediaItem)
      .setRemoveAudio(spec.removeAudio)
      .setEffects(
        Effects(
          /* audioProcessors= */ emptyList(),
          /* videoEffects= */ listOf(Presentation.createForShortSide(spec.shortSidePx)),
        ),
      )
      .build()

    val encoderFactory = DefaultEncoderFactory.Builder(context)
      .setRequestedVideoEncoderSettings(
        VideoEncoderSettings.Builder()
          .setBitrate(spec.videoBitrateBps)
          .build(),
      )
      .build()

    val transformer = Transformer.Builder(context)
      .setVideoMimeType(MimeTypes.VIDEO_H264)
      .setEncoderFactory(encoderFactory)
      .addListener(
        object : Transformer.Listener {
          override fun onCompleted(composition: Composition, exportResult: ExportResult) {
            if (continuation.isActive) {
              continuation.resume(true)
            }
          }

          override fun onError(
            composition: Composition,
            exportResult: ExportResult,
            exportException: ExportException,
          ) {
            if (BuildConfig.DEBUG) {
              Log.w(TAG, "Media3 export error: ${exportException.errorCodeName}", exportException)
            }
            if (continuation.isActive) {
              continuation.resume(false)
            }
          }
        },
      )
      .build()

    continuation.invokeOnCancellation {
      runCatching { transformer.cancel() }
    }

    try {
      transformer.start(editedItem, outputFile.absolutePath)
    } catch (e: Exception) {
      if (BuildConfig.DEBUG) {
        Log.w(TAG, "Failed to start Media3 Transformer: ${e.message}", e)
      }
      if (continuation.isActive) {
        continuation.resume(false)
      }
    }
  }
}
