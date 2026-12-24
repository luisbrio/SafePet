package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

sealed interface PreparedMedia {
  data class Image(val base64: String, val previewBitmap: Bitmap) : PreparedMedia
  data class Video(
    val videoBase64: String?,
    val thumbnailBase64: String,
    val previewBitmap: Bitmap,
    val clipWasTooLargeForCloud: Boolean,
  ) : PreparedMedia
}

object MediaHelper {

  private const val MAX_IMAGE_BYTES = 140_000
  private const val MAX_VIDEO_BYTES = 480_000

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
    val original =
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream)
      } ?: return null

    val scaled = scaleDownBitmap(original, maxDimension = 840)
    if (scaled !== original) original.recycle()

    val compressed = compressBitmapToLimit(scaled, MAX_IMAGE_BYTES)
    val base64 = Base64.encodeToString(compressed, Base64.NO_WRAP)
    return PreparedMedia.Image(base64 = base64, previewBitmap = scaled)
  }

  private fun processVideo(context: Context, uri: Uri): PreparedMedia.Video? {
    val retriever = MediaMetadataRetriever()
    val frame: Bitmap =
      try {
        retriever.setDataSource(context, uri)
        retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
          ?: retriever.frameAtTime
      } catch (_: Exception) {
        null
      } finally {
        runCatching { retriever.release() }
      } ?: return null

    val scaledThumb = scaleDownBitmap(frame, maxDimension = 640)
    if (scaledThumb !== frame) frame.recycle()
    val thumbBytes = compressBitmapToLimit(scaledThumb, 75_000)
    val thumbBase64 = Base64.encodeToString(thumbBytes, Base64.NO_WRAP)

    val videoBytes =
      context.contentResolver.openInputStream(uri)?.use { input ->
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        var total = 0
        var exceeded = false
        while (true) {
          val read = input.read(chunk)
          if (read <= 0) break
          total += read
          if (total > MAX_VIDEO_BYTES) {
            exceeded = true
            break
          }
          buffer.write(chunk, 0, read)
        }
        if (exceeded) null else buffer.toByteArray()
      }

    val videoBase64 = videoBytes?.let { Base64.encodeToString(it, Base64.NO_WRAP) }
    return PreparedMedia.Video(
      videoBase64 = videoBase64,
      thumbnailBase64 = thumbBase64,
      previewBitmap = scaledThumb,
      clipWasTooLargeForCloud = videoBase64 == null,
    )
  }

  private fun scaleDownBitmap(bitmap: Bitmap, maxDimension: Int): Bitmap {
    val maxSide = max(bitmap.width, bitmap.height)
    if (maxSide <= maxDimension) return bitmap
    val ratio = maxDimension.toFloat() / maxSide.toFloat()
    val newWidth = (bitmap.width * ratio).toInt().coerceAtLeast(1)
    val newHeight = (bitmap.height * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
  }

  private fun compressBitmapToLimit(bitmap: Bitmap, maxBytes: Int): ByteArray {
    var quality = 82
    val out = ByteArrayOutputStream()
    do {
      out.reset()
      bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
      quality -= 10
    } while (out.size() > maxBytes && quality >= 30)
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
      var sampleSize = 1
      val rawMax = max(options.outWidth, options.outHeight)
      while (rawMax / (sampleSize * 2) >= maxDimension) {
        sampleSize *= 2
      }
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
