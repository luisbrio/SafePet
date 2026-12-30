package com.example

import android.content.Context
import android.graphics.ColorMatrix
import androidx.test.core.app.ApplicationProvider
import com.example.ui.components.buildNightMapColorMatrix
import com.example.util.ThemeMode
import com.example.util.ThemePreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeModeAndDarkMapTest {

  private fun applyMatrix(matrix: ColorMatrix, r: Int, g: Int, b: Int, a: Int = 255): FloatArray {
    val m = matrix.array
    val outR = (m[0] * r + m[1] * g + m[2] * b + m[3] * a + m[4]).coerceIn(0f, 255f)
    val outG = (m[5] * r + m[6] * g + m[7] * b + m[8] * a + m[9]).coerceIn(0f, 255f)
    val outB = (m[10] * r + m[11] * g + m[12] * b + m[13] * a + m[14]).coerceIn(0f, 255f)
    val outA = (m[15] * r + m[16] * g + m[17] * b + m[18] * a + m[19]).coerceIn(0f, 255f)
    return floatArrayOf(outR, outG, outB, outA)
  }

  @Test
  fun fromKey_parsesValidKeysAndDefaultsToSystem() {
    assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("system"))
    assertEquals(ThemeMode.LIGHT, ThemeMode.fromKey("light"))
    assertEquals(ThemeMode.DARK, ThemeMode.fromKey("dark"))
    assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey(null))
    assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("unknown_mode"))
  }

  @Test
  fun resolveIsDark_coversAllSixCombinations() {
    assertFalse(ThemePreferences.resolveIsDark(ThemeMode.SYSTEM, systemInDarkTheme = false))
    assertTrue(ThemePreferences.resolveIsDark(ThemeMode.SYSTEM, systemInDarkTheme = true))

    assertFalse(ThemePreferences.resolveIsDark(ThemeMode.LIGHT, systemInDarkTheme = false))
    assertFalse(ThemePreferences.resolveIsDark(ThemeMode.LIGHT, systemInDarkTheme = true))

    assertTrue(ThemePreferences.resolveIsDark(ThemeMode.DARK, systemInDarkTheme = false))
    assertTrue(ThemePreferences.resolveIsDark(ThemeMode.DARK, systemInDarkTheme = true))
  }

  @Test
  fun nightMapColorMatrix_invertsLightLandToSoftBlueAndLiftsLabels() {
    val matrix = buildNightMapColorMatrix()

    // Typical OpenStreetMap light land tile: rgb(242, 239, 233)
    val land = applyMatrix(matrix, 242, 239, 233)
    val landLuminance = 0.2126f * land[0] + 0.7152f * land[1] + 0.0722f * land[2]
    assertTrue("Expected soft dark land luminance in 55..85, got $landLuminance", landLuminance in 55f..85f)
    assertTrue("Expected cool tint B >= G >= R for land, got ${land.contentToString()}", land[2] >= land[1] && land[1] >= land[0])
    assertEquals(255f, land[3], 0.01f)

    // Typical dark street label / border: rgb(60, 60, 60)
    val label = applyMatrix(matrix, 60, 60, 60)
    val labelLuminance = 0.2126f * label[0] + 0.7152f * label[1] + 0.0722f * label[2]
    assertTrue("Expected lifted readable label luminance > 150, got $labelLuminance", labelLuminance > 150f)
    assertTrue("Expected label brighter than land", labelLuminance > landLuminance + 90f)
    assertEquals(255f, label[3], 0.01f)
  }

  @Test
  fun themePreferences_persistsAndReadsSelectedMode() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()

    ThemePreferences.setThemeMode(context, ThemeMode.DARK)
    assertEquals(ThemeMode.DARK, ThemePreferences.themeModeFlow(context).first())

    ThemePreferences.setThemeMode(context, ThemeMode.LIGHT)
    assertEquals(ThemeMode.LIGHT, ThemePreferences.themeModeFlow(context).first())

    ThemePreferences.setThemeMode(context, ThemeMode.SYSTEM)
    assertEquals(ThemeMode.SYSTEM, ThemePreferences.themeModeFlow(context).first())
  }
}
