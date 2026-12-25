package com.example

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityOrientationTest {

  private fun config(
    smallestWidthDp: Int,
    widthDp: Int,
    heightDp: Int,
  ): Configuration = Configuration().apply {
    smallestScreenWidthDp = smallestWidthDp
    screenWidthDp = widthDp
    screenHeightDp = heightDp
  }

  @Test
  fun phonePortraitAndLandscape_lockToPortrait() {
    val portraitPhone = config(smallestWidthDp = 412, widthDp = 412, heightDp = 915)
    assertTrue(MainActivity.isCompactPhoneScreen(portraitPhone))
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
      MainActivity.resolveRequestedOrientation(portraitPhone),
    )

    val landscapePhone = config(smallestWidthDp = 412, widthDp = 915, heightDp = 412)
    assertTrue(MainActivity.isCompactPhoneScreen(landscapePhone))
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
      MainActivity.resolveRequestedOrientation(landscapePhone),
    )
  }

  @Test
  fun largePhoneAndFoldableOuterScreen_lockToPortrait() {
    val largePhone = config(smallestWidthDp = 430, widthDp = 430, heightDp = 932)
    assertTrue(MainActivity.isCompactPhoneScreen(largePhone))
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
      MainActivity.resolveRequestedOrientation(largePhone),
    )
  }

  @Test
  fun tabletAndFoldableInnerScreen_allowFullUserRotation() {
    val tablet7Inch = config(smallestWidthDp = 600, widthDp = 600, heightDp = 960)
    assertFalse(MainActivity.isCompactPhoneScreen(tablet7Inch))
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_FULL_USER,
      MainActivity.resolveRequestedOrientation(tablet7Inch),
    )

    val tabletLandscapeShortHeight = config(smallestWidthDp = 800, widthDp = 1280, heightDp = 580)
    assertFalse(MainActivity.isCompactPhoneScreen(tabletLandscapeShortHeight))
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_FULL_USER,
      MainActivity.resolveRequestedOrientation(tabletLandscapeShortHeight),
    )
  }

  @Test
  fun undefinedSmallestWidth_fallsBackToWidthAndHeightBreakpoints() {
    val phoneFallback = config(smallestWidthDp = 0, widthDp = 390, heightDp = 844)
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
      MainActivity.resolveRequestedOrientation(phoneFallback),
    )

    val tabletFallback = config(smallestWidthDp = 0, widthDp = 800, heightDp = 1280)
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_FULL_USER,
      MainActivity.resolveRequestedOrientation(tabletFallback),
    )
  }
}
