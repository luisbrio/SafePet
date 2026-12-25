package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.MainActivity
import com.example.R
import com.example.data.model.PetPost
import com.example.data.model.PostCategory
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

val Context.safepetPrefs by preferencesDataStore(name = "safepet_alert_prefs")

object NearbyNotificationManager {

  const val CHANNEL_ID = "safepet_nearby_alerts"
  const val EXTRA_POST_ID = "extra_post_id"
  private const val WORK_NAME = "safepet_nearby_poll"

  private val KEY_SEEN_POST_IDS = stringSetPreferencesKey("seen_post_ids")
  private val KEY_NOTIFIED_EXPIRING_KEYS = stringSetPreferencesKey("notified_expiring_keys")
  private val KEY_NOTIF_ENABLED = booleanPreferencesKey("notif_enabled")
  private val KEY_RADIUS_KM = intPreferencesKey("alert_radius_km")
  private val KEY_LAST_LAT = doublePreferencesKey("last_lat")
  private val KEY_LAST_LNG = doublePreferencesKey("last_lng")

  fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val channel = NotificationChannel(
        CHANNEL_ID,
        context.getString(R.string.notification_channel_name),
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = context.getString(R.string.notification_channel_desc)
      }
      manager.createNotificationChannel(channel)
    }
  }

  suspend fun saveAlertPreferences(
    context: Context,
    enabled: Boolean,
    radiusKm: Int,
    lat: Double?,
    lng: Double?,
  ) {
    context.safepetPrefs.edit { prefs ->
      prefs[KEY_NOTIF_ENABLED] = enabled
      prefs[KEY_RADIUS_KM] = radiusKm.coerceIn(1, 50)
      if (lat != null && lng != null) {
        prefs[KEY_LAST_LAT] = lat
        prefs[KEY_LAST_LNG] = lng
      }
    }
    syncBackgroundWorker(context, enabled)
  }

  suspend fun seedInitialSeenPosts(context: Context, posts: List<PetPost>) {
    context.safepetPrefs.edit { prefs ->
      val existing = prefs[KEY_SEEN_POST_IDS].orEmpty()
      if (existing.isEmpty() && posts.isNotEmpty()) {
        prefs[KEY_SEEN_POST_IDS] = posts.map { it.id }.take(200).toSet()
      }
    }
  }

  suspend fun getSavedLocation(context: Context): Pair<Double, Double>? {
    val prefs = context.safepetPrefs.data.first()
    val lat = prefs[KEY_LAST_LAT]
    val lng = prefs[KEY_LAST_LNG]
    return if (lat != null && lng != null) lat to lng else null
  }

  suspend fun getSavedSettings(context: Context): Pair<Boolean, Int> {
    val prefs = context.safepetPrefs.data.first()
    val enabled = prefs[KEY_NOTIF_ENABLED] ?: true
    val radius = prefs[KEY_RADIUS_KM] ?: 5
    return enabled to radius
  }

  suspend fun notifyIfNewNearbyPosts(
    context: Context,
    posts: List<PetPost>,
    currentUserId: String,
    userLat: Double,
    userLng: Double,
    radiusKm: Int,
    notificationsEnabled: Boolean,
  ): List<PetPost> {
    if (!notificationsEnabled) return emptyList()
    ensureChannel(context)

    val prefs = context.safepetPrefs.data.first()
    val seen = prefs[KEY_SEEN_POST_IDS].orEmpty()

    val nearbyNew = posts.filter { post ->
      post.id.isNotBlank() &&
        post.status == "active" &&
        post.authorId != currentUserId &&
        post.id !in seen &&
        LocationHelper.distanceKm(userLat, userLng, post.latitude, post.longitude) <= radiusKm.toDouble()
    }

    if (nearbyNew.isEmpty()) return emptyList()

    context.safepetPrefs.edit { editPrefs ->
      val updated = (editPrefs[KEY_SEEN_POST_IDS].orEmpty() + nearbyNew.map { it.id })
      editPrefs[KEY_SEEN_POST_IDS] = updated.toList().takeLast(250).toSet()
    }

    if (hasNotificationPermission(context)) {
      nearbyNew.take(3).forEach { post ->
        val dist = LocationHelper.distanceKm(userLat, userLng, post.latitude, post.longitude)
        showPostNotification(context, post, dist)
      }
    }

    return nearbyNew
  }

  suspend fun notifyIfExpiringPosts(
    context: Context,
    currentUserId: String,
    posts: List<PetPost>,
    adoptions: List<com.example.data.model.AdoptionPost> = emptyList(),
  ): Int {
    ensureChannel(context)
    val prefs = context.safepetPrefs.data.first()
    val alreadyNotified = prefs[KEY_NOTIFIED_EXPIRING_KEYS].orEmpty()
    val newKeys = mutableListOf<String>()
    var sentCount = 0

    val expiringPosts = posts.mapNotNull { post ->
      if (post.authorId != currentUserId || post.id.isBlank()) return@mapNotNull null
      val state = PostExpirationPolicy.evaluatePost(post)
      if (state is ExpirationState.ExpiringSoon) {
        val key = "post_${post.id}_${state.expiresAtMs}"
        if (key !in alreadyNotified) Triple(post, state.daysRemaining, key) else null
      } else {
        null
      }
    }

    val expiringAdoptions = adoptions.mapNotNull { adoption ->
      if (adoption.authorId != currentUserId || adoption.id.isBlank()) return@mapNotNull null
      val state = PostExpirationPolicy.evaluateAdoption(adoption)
      if (state is ExpirationState.ExpiringSoon) {
        val key = "adopt_${adoption.id}_${state.expiresAtMs}"
        if (key !in alreadyNotified) Triple(adoption, state.daysRemaining, key) else null
      } else {
        null
      }
    }

    if (expiringPosts.isEmpty() && expiringAdoptions.isEmpty()) return 0

    expiringPosts.forEach { (post, days, key) ->
      newKeys.add(key)
      if (hasNotificationPermission(context)) {
        showExpiringNotification(
          context = context,
          notificationId = key.hashCode(),
          title = "Tu aviso está por cerrarse (${PostExpirationPolicy.formatCountdownLabel(days)})",
          body = "«${post.title}». Ábrelo para extenderlo +7 días o marcarlo resuelto.",
          openPostId = post.id,
        )
        sentCount++
      }
    }

    expiringAdoptions.forEach { (adoption, days, key) ->
      newKeys.add(key)
      if (hasNotificationPermission(context)) {
        showExpiringNotification(
          context = context,
          notificationId = key.hashCode(),
          title = "Adopción por cerrarse (${PostExpirationPolicy.formatCountdownLabel(days)})",
          body = "«${adoption.petName}». Ábrelo en Adopción para extenderlo +7 días o marcarlo adoptado.",
          openPostId = null,
        )
        sentCount++
      }
    }

    context.safepetPrefs.edit { editPrefs ->
      val merged = editPrefs[KEY_NOTIFIED_EXPIRING_KEYS].orEmpty() + newKeys
      editPrefs[KEY_NOTIFIED_EXPIRING_KEYS] = merged.toList().takeLast(200).toSet()
    }

    return sentCount
  }

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  @Suppress("MissingPermission")
  private fun showExpiringNotification(
    context: Context,
    notificationId: Int,
    title: String,
    body: String,
    openPostId: String?,
  ) {
    if (!hasNotificationPermission(context)) return
    val intent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      if (!openPostId.isNullOrBlank()) {
        putExtra(EXTRA_POST_ID, openPostId)
      }
    }
    val pendingIntent = PendingIntent.getActivity(
      context,
      notificationId,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_notification_paw)
      .setContentTitle(title)
      .setContentText(body)
      .setStyle(NotificationCompat.BigTextStyle().bigText(body))
      .setPriority(NotificationCompat.PRIORITY_DEFAULT)
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)
      .build()
    runCatching {
      NotificationManagerCompat.from(context).notify(notificationId, notification)
    }
  }

  @Suppress("MissingPermission")
  private fun showPostNotification(context: Context, post: PetPost, distanceKm: Double) {
    if (!hasNotificationPermission(context)) return
    val categoryBadge = when (post.postCategory) {
      PostCategory.LOST -> "Mascota perdida cerca"
      PostCategory.FOUND -> "Mascota encontrada cerca"
      PostCategory.ABUSE -> "Alerta de maltrato animal"
    }
    val distLabel = LocationHelper.formatDistance(distanceKm)
    val intent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(EXTRA_POST_ID, post.id)
    }
    val pendingIntent = PendingIntent.getActivity(
      context,
      post.id.hashCode(),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_notification_paw)
      .setContentTitle("$categoryBadge • $distLabel")
      .setContentText(post.title)
      .setStyle(
        NotificationCompat.BigTextStyle()
          .bigText("${post.title}\n${post.locationLabel.ifBlank { "Cerca de tu zona" }}")
      )
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)
      .build()

    runCatching {
      NotificationManagerCompat.from(context).notify(post.id.hashCode(), notification)
    }
  }

  fun syncBackgroundWorker(context: Context, enabled: Boolean) {
    val wm = WorkManager.getInstance(context.applicationContext)
    if (!enabled) {
      wm.cancelUniqueWork(WORK_NAME)
      return
    }
    val request = PeriodicWorkRequestBuilder<NearbyAlertWorker>(15, TimeUnit.MINUTES)
      .setConstraints(
        Constraints.Builder()
          .setRequiredNetworkType(NetworkType.CONNECTED)
          .build()
      )
      .build()
    wm.enqueueUniquePeriodicWork(
      WORK_NAME,
      ExistingPeriodicWorkPolicy.KEEP,
      request,
    )
  }
}
