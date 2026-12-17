package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationHelperTest {

  @Test
  fun distanceKm_samePoint_isZero() {
    val dist = LocationHelper.distanceKm(-33.4372, -70.6506, -33.4372, -70.6506)
    assertEquals(0.0, dist, 0.0001)
  }

  @Test
  fun distanceKm_nearbyPoints_returnsExpectedKilometers() {
    // ~1.11 km per 0.01 degree of latitude
    val dist = LocationHelper.distanceKm(-33.4372, -70.6506, -33.4472, -70.6506)
    assertTrue("Expected ~1.11 km, got $dist", dist in 1.05..1.18)
  }

  @Test
  fun formatDistance_formatsMetersAndKilometers() {
    assertEquals("A 350 m", LocationHelper.formatDistance(0.35))
    assertTrue(LocationHelper.formatDistance(2.4).startsWith("A 2"))
  }
}
