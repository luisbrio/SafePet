package com.example.util

import com.example.data.model.AdoptionPost
import com.example.data.model.PetPost
import com.example.data.storage.FirestoreInlineMediaStorage
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostExpirationPolicyTest {

  private fun ts(ms: Long): Timestamp = Timestamp(ms / 1000L, ((ms % 1000L) * 1_000_000L).toInt())

  @Test
  fun evaluatePost_transitionsThroughActiveWarningExpiredAndInactive() {
    val now = 1_750_000_000_000L
    val day = PostExpirationPolicy.DAY_MS

    val activePost = PetPost(id = "p1", status = "active", expiresAt = ts(now + 10 * day))
    val activeState = PostExpirationPolicy.evaluatePost(activePost, now)
    assertTrue(activeState is ExpirationState.Active)
    assertEquals(10, (activeState as ExpirationState.Active).daysRemaining)

    val warningPost = PetPost(id = "p2", status = "active", expiresAt = ts(now + 2 * day))
    val warningState = PostExpirationPolicy.evaluatePost(warningPost, now)
    assertTrue(warningState is ExpirationState.ExpiringSoon)
    assertEquals(2, (warningState as ExpirationState.ExpiringSoon).daysRemaining)

    val expiredPost = PetPost(id = "p3", status = "active", expiresAt = ts(now - 60_000L))
    assertTrue(PostExpirationPolicy.evaluatePost(expiredPost, now) is ExpirationState.Expired)

    val resolvedPost = PetPost(id = "p4", status = "resolved", expiresAt = ts(now - day))
    assertTrue(PostExpirationPolicy.evaluatePost(resolvedPost, now) is ExpirationState.Inactive)
  }

  @Test
  fun evaluateAdoption_usesFallbackForLegacyPostsWithoutExpiresAt() {
    val now = 1_750_000_000_000L
    val day = PostExpirationPolicy.DAY_MS

    val legacyWarning = AdoptionPost(
      id = "a1",
      status = "available",
      expiresAt = null,
      updatedAt = ts(now - 12 * day),
    )
    val state = PostExpirationPolicy.evaluateAdoption(legacyWarning, now)
    assertTrue(state is ExpirationState.ExpiringSoon)
    assertEquals(2, (state as ExpirationState.ExpiringSoon).daysRemaining)

    val legacyExpired = AdoptionPost(
      id = "a2",
      status = "available",
      expiresAt = null,
      createdAt = ts(now - 15 * day),
    )
    assertTrue(PostExpirationPolicy.evaluateAdoption(legacyExpired, now) is ExpirationState.Expired)
  }

  @Test
  fun computeExtendedExpiryMs_addsSevenDaysFromFutureOrNow() {
    val now = 1_750_000_000_000L
    val day = PostExpirationPolicy.DAY_MS

    val fromFuture = PostExpirationPolicy.computeExtendedExpiryMs(now + 2 * day, now)
    assertEquals(now + 9 * day, fromFuture)

    val fromPast = PostExpirationPolicy.computeExtendedExpiryMs(now - 3 * day, now)
    assertEquals(now + 7 * day, fromPast)
  }

  @Test
  fun formatCountdownLabel_returnsExpectedSpanishLabels() {
    assertEquals("Vence hoy", PostExpirationPolicy.formatCountdownLabel(0))
    assertEquals("Vence en 1 día", PostExpirationPolicy.formatCountdownLabel(1))
    assertEquals("Vence en 3 días", PostExpirationPolicy.formatCountdownLabel(3))
  }

  @Test
  fun firestoreInlineMediaStorage_filtersNonHttpsUrlsAndMarksPurge() {
    val created = FirestoreInlineMediaStorage.postMediaCreateFields(
      mediaType = "image",
      mediaBase64 = "abc",
      thumbnailBase64 = null,
      mediaUrl = "http://insecure.example/a.webp",
      thumbnailUrl = "https://cdn.example/t.webp",
    )
    assertEquals("firestore", created["storageProvider"])
    assertFalse(created.containsKey("mediaUrl"))
    assertEquals("https://cdn.example/t.webp", created["thumbnailUrl"])

    val purged = FirestoreInlineMediaStorage.postMediaPurgeFields()
    assertEquals("none", purged["mediaType"])
    assertTrue(purged.containsKey("mediaPurgedAt"))
  }
}
