package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.ExifInterface
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaHelperOptimizationTest {

  @Test
  fun calculateInSampleSize_reducesLargePhotosSafely() {
    assertEquals(1, MediaHelper.calculateInSampleSize(720, 540, 720))
    assertEquals(2, MediaHelper.calculateInSampleSize(2000, 1500, 720))
    assertEquals(4, MediaHelper.calculateInSampleSize(4000, 3000, 720))
    assertEquals(1, MediaHelper.calculateInSampleSize(400, 300, 720))
  }

  @Test
  fun computeTargetDimensions_preservesAspectRatioAndNeverUpscales() {
    // Landscape
    assertEquals(720 to 540, MediaHelper.computeTargetDimensions(4000, 3000, 720))
    // Portrait
    assertEquals(405 to 720, MediaHelper.computeTargetDimensions(1080, 1920, 720))
    // Square
    assertEquals(720 to 720, MediaHelper.computeTargetDimensions(1440, 1440, 720))
    // Already small — never upscale
    assertEquals(400 to 300, MediaHelper.computeTargetDimensions(400, 300, 720))
  }

  @Test
  fun applyExifOrientation_rotatesPortraitAndLandscapeCorrectly() {
    val src = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888)
    src.eraseColor(Color.RED)

    val rotated90 = MediaHelper.applyExifOrientation(src, ExifInterface.ORIENTATION_ROTATE_90)
    assertEquals(100, rotated90.width)
    assertEquals(200, rotated90.height)

    val rotated270 = MediaHelper.applyExifOrientation(src, ExifInterface.ORIENTATION_ROTATE_270)
    assertEquals(100, rotated270.width)
    assertEquals(200, rotated270.height)

    val normal = MediaHelper.applyExifOrientation(src, ExifInterface.ORIENTATION_NORMAL)
    assertEquals(200, normal.width)
    assertEquals(100, normal.height)
  }

  @Test
  fun compressBitmapToWebpLimit_producesValidWebpWithinLimits() {
    val src = Bitmap.createBitmap(720, 540, Bitmap.Config.ARGB_8888)
    src.eraseColor(Color.rgb(212, 110, 68))

    val imageBytes = MediaHelper.compressBitmapToWebpLimit(src, MediaHelper.MAX_IMAGE_BYTES)
    assertTrue("Expected non-empty WebP output", imageBytes.isNotEmpty())
    assertTrue(
      "Expected WebP output <= ${MediaHelper.MAX_IMAGE_BYTES} bytes, got ${imageBytes.size}",
      imageBytes.size <= MediaHelper.MAX_IMAGE_BYTES,
    )

    val thumb = MediaHelper.scaleDownBitmap(src, MediaHelper.MAX_THUMBNAIL_DIMENSION)
    val thumbBytes = MediaHelper.compressBitmapToWebpLimit(thumb, MediaHelper.MAX_THUMBNAIL_BYTES)
    assertTrue(
      "Expected thumbnail <= ${MediaHelper.MAX_THUMBNAIL_BYTES} bytes, got ${thumbBytes.size}",
      thumbBytes.size <= MediaHelper.MAX_THUMBNAIL_BYTES,
    )
  }

  @Test
  fun writeTempVideoFile_sanitizesPostIdInsideCacheDir() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val payload = Base64.encodeToString(byteArrayOf(0, 1, 2, 3), Base64.NO_WRAP)

    val file = MediaHelper.writeTempVideoFile(context, "../traversal/post_123", payload)
    assertNotNull(file)
    assertEquals(context.cacheDir.canonicalFile, file!!.parentFile)
    assertEquals("safepet_vid_traversalpost_123.mp4", file.name)
    file.delete()
  }

  @Test
  fun rotateImageBitmap_rotatesDimensionsAndProducesValidWebpBase64() = kotlinx.coroutines.test.runTest {
    val src = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888)
    src.eraseColor(Color.rgb(228, 108, 72))

    val rotated = MediaHelper.rotateImageBitmap(src, degrees = 90f)
    assertEquals(100, rotated.previewBitmap.width)
    assertEquals(200, rotated.previewBitmap.height)
    assertTrue(rotated.base64.isNotBlank())

    val decoded = MediaHelper.decodeBase64Bitmap(rotated.base64)
    assertNotNull(decoded)
    assertEquals(100, decoded!!.width)
    assertEquals(200, decoded.height)
  }
}
