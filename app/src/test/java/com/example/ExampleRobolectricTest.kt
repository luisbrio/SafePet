package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("SafePet", appName)
    assertEquals(
      "Mapa solidario para reunir mascotas con sus familias, combatir el maltrato animal y promover la adopción responsable.",
      context.getString(R.string.auth_subtitle),
    )
    assertEquals("caveat", context.resources.getResourceEntryName(R.font.caveat))
  }
}
