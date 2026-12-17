package com.example.util

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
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
    if (!enabled) return Result.success()

    val savedLocation = NearbyNotificationManager.getSavedLocation(applicationContext)
      ?: return Result.success()

    val repo = SafePetRepository(applicationContext)
    val posts = repo.fetchRecentActivePostsOnce().getOrNull() ?: return Result.retry()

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
