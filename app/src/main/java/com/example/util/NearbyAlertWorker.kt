package com.example.util

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.repository.AdoptionRepository
import com.example.data.repository.SafePetRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class NearbyAlertWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val user = Firebase.auth.currentUser ?: return Result.success()
    val (enabled, radiusKm) = NearbyNotificationManager.getSavedSettings(applicationContext)

    val repo = SafePetRepository(applicationContext)
    val adoptionRepo = AdoptionRepository(applicationContext)

    val posts = repo.fetchRecentActivePostsOnce().getOrNull() ?: return Result.retry()
    val adoptions = adoptionRepo.fetchAdoptionsOnce().getOrNull().orEmpty()

    // Lifecycle sweep for the signed-in author's own expired items
    repo.resolveAndPurgeExpiredPosts(user.uid, posts)
    adoptionRepo.closeAndPurgeExpiredAdoptions(user.uid, adoptions)

    // Pre-expiry warning notifications (3 days before closure)
    NearbyNotificationManager.notifyIfExpiringPosts(
      context = applicationContext,
      currentUserId = user.uid,
      posts = posts,
      adoptions = adoptions,
    )

    if (!enabled) return Result.success()
    val savedLocation = NearbyNotificationManager.getSavedLocation(applicationContext)
      ?: return Result.success()

    NearbyNotificationManager.notifyIfNewNearbyPosts(
      context = applicationContext,
      posts = posts,
      currentUserId = user.uid,
      userLat = savedLocation.first,
      userLng = savedLocation.second,
      radiusKm = radiusKm,
      notificationsEnabled = true,
    )
    return Result.success()
  }
}
