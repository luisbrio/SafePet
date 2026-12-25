package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

sealed interface PreparedMedia {
  data class Image(val base64: String, val previewBitmap: Bitmap) : PreparedMedia
  data class Video(
    val videoBase64: String?,
    val thumbnailBase64: String,
    val previewBitmap: Bitmap,
    val clipWasTooLargeForCloud: Boolean,
    val wasOptimized: Boolean = false,
    val durationSec: Int? = null,
  ) : PreparedMedia
}

object MediaHelper {

  const val MAX_IMAGE_DIMENSION = 720
  const val MAX_IMAGE_BYTES = 95_000
  const val MAX_THUMBNAIL_DIMENSION = 480
  const val MAX_THUMBNAIL_BYTES = 45_000
  const val MAX_VIDEO_BYTES = 460_000
  const val MAX_VIDEO_DURATION_MS = 6_000L

  suspend fun processPickedMedia(context: Context, uri: Uri): PreparedMedia? =
    withContext(Dispatchers.IO) {
      val mime = context.contentResolver.getType(uri).orEmpty()
      if (mime.startsWith("video/")) {
        processVideo(context, uri)
      } else {
        processImage(context, uri)
      }
    }

  private fun processImage(context: Context, uri: Uri): PreparedMedia.Image? {
    val sampled = decodeSampledBitmap(context, uri, MAX_IMAGE_DIMENSION) ?: return null
    val orientation = readExifOrientation(context, uri)
    val oriented = applyExifOrientation(sampled, orientation)
    if (oriented !== sampled) sampled.recycle()

    val scaled = scaleDownBitmap(oriented, maxDimension = MAX_IMAGE_DIMENSION)
    if (scaled !== oriented) oriented.recycle()

    val compressed = compressBitmapToWebpLimit(scaled, MAX_IMAGE_BYTES)
    val base64 = Base64.encodeToString(compressed, Base64.NO_WRAP)
    return PreparedMedia.Image(base64 = base64, previewBitmap = scaled)
  }

  suspend fun decodeOrientedBitmap(
    context: Context,
    uri: Uri,
    maxDimension: Int = 1600,
  ): Bitmap? = withContext(Dispatchers.IO) {
    val sampled = decodeSampledBitmap(context, uri, maxDimension) ?: return@withContext null
    val orientation = readExifOrientation(context, uri)
    val oriented = applyExifOrientation(sampled, orientation)
    if (oriented !== sampled) sampled.recycle()
    val scaled = scaleDownBitmap(oriented, maxDimension = maxDimension)
    if (scaled !== oriented) oriented.recycle()
    scaled
  }

  suspend fun prepareImageFromBitmap(source: Bitmap): PreparedMedia.Image =
    withContext(Dispatchers.Default) {
      val scaled = scaleDownBitmap(source, maxDimension = MAX_IMAGE_DIMENSION)
      val safeCopy = if (scaled === source) {
        source.copy(Bitmap.Config.ARGB_8888, false) ?: source
      } else {
        scaled
      }
      val compressed = compressBitmapToWebpLimit(safeCopy, MAX_IMAGE_BYTES)
      val base64 = Base64.encodeToString(compressed, Base64.NO_WRAP)
      PreparedMedia.Image(base64 = base64, previewBitmap = safeCopy)
    }

  suspend fun rotateImageBitmap(
    source: Bitmap,
    degrees: Float = 90f,
  ): PreparedMedia.Image = withContext(Dispatchers.Default) {
    val matrix = Matrix().apply { postRotate(degrees) }
    val rotated = runCatching {
      Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }.getOrDefault(source)
    prepareImageFromBitmap(rotated)
  }

  fun createPosterScanTempFile(context: Context): File {
    val dir = File(context.cacheDir, "poster_scans").apply { mkdirs() }
    return File(dir, "scan_${java.util.UUID.randomUUID()}.jpg")
  }

  @OptIn(UnstableApi::class)
  private suspend fun processVideo(context: Context, uri: Uri): PreparedMedia.Video? {
    val retriever = MediaMetadataRetriever()
    val frame: Bitmap?
    val durationMs: Long
    try {
      retriever.setDataSource(context, uri)
      durationMs = retriever
        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
        ?.toLongOrNull() ?: 0L
      frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        ?: retriever.frameAtTime
    } catch (_: Exception) {
      return null
    } finally {
      runCatching { retriever.release() }
    }
    if (frame == null) return null

    val scaledThumb = scaleDownBitmap(frame, maxDimension = MAX_THUMBNAIL_DIMENSION)
    if (scaledThumb !== frame) frame.recycle()
    val thumbBytes = compressBitmapToWebpLimit(scaledThumb, MAX_THUMBNAIL_BYTES)
    val thumbBase64 = Base64.encodeToString(thumbBytes, Base64.NO_WRAP)

    val directBytes = if (durationMs in 1L..MAX_VIDEO_DURATION_MS) {
      readBytesWithinLimit(context, uri, MAX_VIDEO_BYTES)
    } else {
      null
    }

    if (directBytes != null) {
      val durationSec = ((durationMs + 500L) / 1000L).toInt().coerceAtLeast(1)
      return PreparedMedia.Video(
        videoBase64 = Base64.encodeToString(directBytes, Base64.NO_WRAP),
        thumbnailBase64 = thumbBase64,
        previewBitmap = scaledThumb,
        clipWasTooLargeForCloud = false,
        wasOptimized = false,
        durationSec = durationSec,
      )
    }

    val optimized = VideoOptimizer.optimizeForUpload(
      context = context,
      sourceUri = uri,
      sourceDurationMs = durationMs,
    )

    if (optimized != null) {
      return PreparedMedia.Video(
        videoBase64 = Base64.encodeToString(optimized.bytes, Base64.NO_WRAP),
        thumbnailBase64 = thumbBase64,
        previewBitmap = scaledThumb,
        clipWasTooLargeForCloud = false,
        wasOptimized = true,
        durationSec = optimized.durationSec,
      )
    }

    return PreparedMedia.Video(
      videoBase64 = null,
      thumbnailBase64 = thumbBase64,
      previewBitmap = scaledThumb,
      clipWasTooLargeForCloud = true,
      wasOptimized = false,
      durationSec = null,
    )
  }

  private fun readBytesWithinLimit(context: Context, uri: Uri, maxBytes: Int): ByteArray? {
    return runCatching {
      context.contentResolver.openInputStream(uri)?.use { input ->
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        var total = 0
        while (true) {
          val read = input.read(chunk)
          if (read <= 0) break
          total += read
          if (total > maxBytes) return@use null
          buffer.write(chunk, 0, read)
        }
        if (total == 0) null else buffer.toByteArray()
      }
    }.getOrNull()
  }

  internal fun calculateInSampleSize(
    srcWidth: Int,
    srcHeight: Int,
    targetMaxDimension: Int,
  ): Int {
    val maxSide = max(srcWidth, srcHeight)
    if (maxSide <= 0 || targetMaxDimension <= 0) return 1
    var sampleSize = 1
    while (maxSide / (sampleSize * 2) >= targetMaxDimension) {
      sampleSize *= 2
    }
    return sampleSize
  }

  internal fun computeTargetDimensions(
    srcWidth: Int,
    srcHeight: Int,
    maxDimension: Int,
  ): Pair<Int, Int> {
    val w = srcWidth.coerceAtLeast(1)
    val h = srcHeight.coerceAtLeast(1)
    val maxSide = max(w, h)
    if (maxSide <= maxDimension) return w to h
    val ratio = maxDimension.toFloat() / maxSide.toFloat()
    val newWidth = (w * ratio).roundToInt().coerceAtLeast(1)
    val newHeight = (h * ratio).roundToInt().coerceAtLeast(1)
    return newWidth to newHeight
  }

  private fun decodeSampledBitmap(
    context: Context,
    uri: Uri,
    targetMaxDimension: Int,
  ): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val boundsOk = context.contentResolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, bounds)
      true
    } ?: false
    if (!boundsOk || bounds.outWidth <= 0 || bounds.outHeight <= 0) {
      return context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream)
      }
    }

    val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, targetMaxDimension)
    val decodeOpts = BitmapFactory.Options().apply {
      inSampleSize = sampleSize
      inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return context.contentResolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, decodeOpts)
    }
  }

  private fun readExifOrientation(context: Context, uri: Uri): Int {
    return runCatching {
      context.contentResolver.openInputStream(uri)?.use { stream ->
        ExifInterface(stream).getAttributeInt(
          ExifInterface.TAG_ORIENTATION,
          ExifInterface.ORIENTATION_NORMAL,
        )
      } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
  }

  internal fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
      ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
      ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
      ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
        matrix.setRotate(180f)
        matrix.postScale(-1f, 1f)
      }
      ExifInterface.ORIENTATION_TRANSPOSE -> {
        matrix.setRotate(90f)
        matrix.postScale(-1f, 1f)
      }
      ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
      ExifInterface.ORIENTATION_TRANSVERSE -> {
        matrix.setRotate(-90f)
        matrix.postScale(-1f, 1f)
      }
      ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
      else -> return bitmap
    }
    return runCatching {
      Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }.getOrDefault(bitmap)
  }

  internal fun scaleDownBitmap(bitmap: Bitmap, maxDimension: Int): Bitmap {
    val (newWidth, newHeight) = computeTargetDimensions(bitmap.width, bitmap.height, maxDimension)
    if (newWidth == bitmap.width && newHeight == bitmap.height) return bitmap
    return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
  }

  internal fun webpCompressFormat(): Bitmap.CompressFormat {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      Bitmap.CompressFormat.WEBP_LOSSY
    } else {
      @Suppress("DEPRECATION")
      Bitmap.CompressFormat.WEBP
    }
  }

  internal fun compressBitmapToWebpLimit(bitmap: Bitmap, maxBytes: Int): ByteArray {
    val format = webpCompressFormat()
    var working = bitmap
    val out = ByteArrayOutputStream()

    for (attempt in 0 until 2) {
      var quality = 80
      do {
        out.reset()
        working.compress(format, quality, out)
        quality -= 8
      } while (out.size() > maxBytes && quality >= 26)

      if (out.size() <= maxBytes || attempt == 1) {
        break
      }

      val nextMax = (max(working.width, working.height) * 0.85f).roundToInt().coerceAtLeast(240)
      val smaller = scaleDownBitmap(working, nextMax)
      if (smaller === working) break
      if (working !== bitmap) working.recycle()
      working = smaller
    }

    if (working !== bitmap) working.recycle()
    return out.toByteArray()
  }

  fun decodeBase64Bitmap(base64: String?): Bitmap? {
    if (base64.isNullOrBlank()) return null
    return runCatching {
      val bytes = Base64.decode(base64, Base64.DEFAULT)
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
  }

  /**
   * Produces a strongly blurred copy of [source] compatible with all Android API levels (24+),
   * ensuring reported images remain obscured even below Android 12 RenderEffect support.
   */
  fun createBlurredPreviewBitmap(source: Bitmap): Bitmap {
    val srcW = source.width.coerceAtLeast(1)
    val srcH = source.height.coerceAtLeast(1)
    val tinyMax = 18f
    val tinyScale = (tinyMax / max(srcW, srcH).toFloat()).coerceAtMost(1f)
    val tinyW = (srcW * tinyScale).toInt().coerceAtLeast(6)
    val tinyH = (srcH * tinyScale).toInt().coerceAtLeast(6)
    val tiny = Bitmap.createScaledBitmap(source, tinyW, tinyH, true)

    val outMax = 160f
    val outScale = (outMax / max(srcW, srcH).toFloat()).coerceAtMost(1f)
    val outW = (srcW * outScale).toInt().coerceAtLeast(32)
    val outH = (srcH * outScale).toInt().coerceAtLeast(32)
    val soft = Bitmap.createScaledBitmap(tiny, outW, outH, true)
    if (tiny !== source && tiny !== soft) tiny.recycle()
    return soft
  }

  fun writeTempVideoFile(context: Context, postId: String, base64: String): File? {
    return runCatching {
      val safeId = postId.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(80)
      if (safeId.isEmpty()) return null
      val cacheRoot = context.cacheDir.canonicalFile
      val file = File(cacheRoot, "safepet_vid_$safeId.mp4").canonicalFile
      if (file.parentFile != cacheRoot) return null
      if (!file.exists()) {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        file.writeBytes(bytes)
      }
      file
    }.getOrNull()
  }

  /**
   * Decodes a bundled drawable resource and removes only the exterior white background
   * connected to the image edges so interior white details (eyes, paws, fur) remain intact.
   */
  suspend fun decodeTransparentEdgeCutout(
    context: Context,
    drawableResId: Int,
    maxDimension: Int = 900,
  ): Bitmap? = withContext(Dispatchers.Default) {
    runCatching {
      val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeResource(context.resources, drawableResId, options)
      val sampleSize = calculateInSampleSize(options.outWidth, options.outHeight, maxDimension)
      val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
      val decoded = BitmapFactory.decodeResource(context.resources, drawableResId, decodeOpts)
        ?: return@runCatching null
      val scaled = scaleDownBitmap(decoded, maxDimension)
      val mutable = if (scaled.isMutable && scaled.config == Bitmap.Config.ARGB_8888) {
        scaled
      } else {
        scaled.copy(Bitmap.Config.ARGB_8888, true).also {
          if (scaled !== decoded) scaled.recycle()
        }
      }
      if (decoded !== mutable) decoded.recycle()

      val w = mutable.width
      val h = mutable.height
      val total = w * h
      val pixels = IntArray(total)
      mutable.getPixels(pixels, 0, w, 0, 0, w, h)

      val visited = BooleanArray(total)
      val queue = IntArray(total)
      var head = 0
      var tail = 0

      fun isBgWhite(argb: Int): Boolean {
        val a = (argb ushr 24) and 0xFF
        if (a < 16) return true
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        return r >= 242 && g >= 242 && b >= 242
      }

      fun enqueueIfBg(idx: Int) {
        if (!visited[idx] && isBgWhite(pixels[idx])) {
          visited[idx] = true
          queue[tail++] = idx
        }
      }

      for (x in 0 until w) {
        enqueueIfBg(x)
        enqueueIfBg((h - 1) * w + x)
      }
      for (y in 0 until h) {
        enqueueIfBg(y * w)
        enqueueIfBg(y * w + (w - 1))
      }

      while (head < tail) {
        val idx = queue[head++]
        pixels[idx] = 0x00FFFFFF
        val x = idx % w
        val y = idx / w
        if (x > 0) enqueueIfBg(idx - 1)
        if (x + 1 < w) enqueueIfBg(idx + 1)
        if (y > 0) enqueueIfBg(idx - w)
        if (y + 1 < h) enqueueIfBg(idx + w)
      }

      // Soften 1px anti-aliased fringe next to removed exterior pixels
      for (y in 1 until h - 1) {
        for (x in 1 until w - 1) {
          val idx = y * w + x
          if (visited[idx]) continue
          val argb = pixels[idx]
          val r = (argb ushr 16) and 0xFF
          val g = (argb ushr 8) and 0xFF
          val b = argb and 0xFF
          val minC = minOf(r, g, b)
          if (minC >= 205 &&
            (visited[idx - 1] || visited[idx + 1] || visited[idx - w] || visited[idx + w])
          ) {
            val newAlpha = ((245 - minC).coerceIn(0, 40) * 255) / 40
            pixels[idx] = (newAlpha shl 24) or (r shl 16) or (g shl 8) or b
          }
        }
      }

      mutable.setPixels(pixels, 0, w, 0, 0, w, h)
      mutable
    }.getOrNull()
  }
}
