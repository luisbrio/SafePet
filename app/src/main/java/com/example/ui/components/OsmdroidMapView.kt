package com.example.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.PetPost
import com.example.data.model.PostCategory
import com.example.data.model.VetClinic
import com.example.util.GeoPointData
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.IRegisterReceiver
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.modules.NetworkAvailabliltyCheck
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.io.File

/**
 * Replacement for osmdroid's [org.osmdroid.tileprovider.util.SimpleRegisterReceiver] that passes
 * [ContextCompat.RECEIVER_NOT_EXPORTED] (required on Android 14+ / targetSdk 34+ to avoid
 * [SecurityException]) and guards against duplicate unregister calls.
 */
internal class SafeRegisterReceiver(context: Context) : IRegisterReceiver {
  private val appContext = context.applicationContext
  private val receivers = mutableSetOf<BroadcastReceiver>()

  override fun registerReceiver(aReceiver: BroadcastReceiver?, aFilter: IntentFilter?): Intent? {
    if (aReceiver == null || aFilter == null) return null
    return runCatching {
      val intent = ContextCompat.registerReceiver(
        appContext,
        aReceiver,
        aFilter,
        ContextCompat.RECEIVER_NOT_EXPORTED,
      )
      synchronized(receivers) {
        receivers.add(aReceiver)
      }
      intent
    }.getOrNull()
  }

  override fun unregisterReceiver(aReceiver: BroadcastReceiver?) {
    if (aReceiver == null) return
    val removed = synchronized(receivers) { receivers.remove(aReceiver) }
    if (removed) {
      runCatching { appContext.unregisterReceiver(aReceiver) }
    }
  }

  override fun destroy() {
    val snapshot = synchronized(receivers) {
      receivers.toList().also { receivers.clear() }
    }
    snapshot.forEach { receiver ->
      runCatching { appContext.unregisterReceiver(receiver) }
    }
  }
}

private class OsmdroidMapHolder(
  var mapView: MapView? = null,
  var isDetached: Boolean = false,
  var lastPosts: List<PetPost>? = null,
  var lastSelectedPostId: String? = null,
  var lastUserLocation: GeoPointData? = null,
  var lastVetClinics: List<VetClinic>? = null,
  var lastSelectedVetClinicId: String? = null,
)

private fun ensureOsmdroidConfigured(context: Context) {
  val appCtx = context.applicationContext
  val config = Configuration.getInstance()
  runCatching {
    val prefs = appCtx.getSharedPreferences("osmdroid", Context.MODE_PRIVATE)
    config.load(appCtx, prefs)
  }
  config.userAgentValue = appCtx.packageName
  runCatching {
    val base = File(appCtx.cacheDir, "osmdroid").apply { mkdirs() }
    val tiles = File(base, "tiles").apply { mkdirs() }
    config.osmdroidBasePath = base
    config.osmdroidTileCache = tiles
  }
}

private fun createSafeMapView(context: Context): MapView {
  ensureOsmdroidConfigured(context)
  val appCtx = context.applicationContext
  val tileProvider = MapTileProviderBasic(
    SafeRegisterReceiver(appCtx),
    NetworkAvailabliltyCheck(appCtx),
    TileSourceFactory.MAPNIK,
    appCtx,
    null,
  )
  return MapView(context, tileProvider).apply {
    setDestroyMode(false)
    setTileSource(TileSourceFactory.MAPNIK)
    setMultiTouchControls(true)
    setBackgroundColor(0xFFF3F1EA.toInt())
    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
    overlayManager.tilesOverlay.apply {
      loadingBackgroundColor = 0xFFF3F1EA.toInt()
      loadingLineColor = 0xFFEAE7DF.toInt()
      setColorFilter(GoogleMapsLightTileFilter)
    }
  }
}

private val GoogleMapsLightTileFilter: ColorMatrixColorFilter by lazy {
  val desaturate = ColorMatrix().apply { setSaturation(0.55f) }
  val brightLift = ColorMatrix(
    floatArrayOf(
      0.86f, 0f, 0f, 0f, 38f,
      0f, 0.87f, 0f, 0f, 38f,
      0f, 0f, 0.85f, 0f, 36f,
      0f, 0f, 0f, 1f, 0f,
    )
  )
  desaturate.postConcat(brightLift)
  ColorMatrixColorFilter(desaturate)
}

private fun createPinDrawable(
  context: Context,
  fillColor: Int,
  strokeColor: Int,
  isSelected: Boolean,
  badgeText: String,
): Drawable {
  val density = context.resources.displayMetrics.density
  val sizeDp = if (isSelected) 48f else 38f
  val w = (sizeDp * density).toInt().coerceAtLeast(1)
  val h = ((sizeDp * 1.25f) * density).toInt().coerceAtLeast(1)
  val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)

  val cx = w / 2f
  val radius = w * 0.40f
  val cy = radius + 3f * density

  val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = 0x33000000
  }
  canvas.drawCircle(cx, h - 4f * density, radius * 0.45f, shadowPaint)

  val pinPath = Path().apply {
    addCircle(cx, cy, radius, Path.Direction.CW)
    moveTo(cx - radius * 0.72f, cy + radius * 0.42f)
    lineTo(cx, h - 4f * density)
    lineTo(cx + radius * 0.72f, cy + radius * 0.42f)
    close()
  }

  val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = fillColor
    style = Paint.Style.FILL
  }
  val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = strokeColor
    style = Paint.Style.STROKE
    strokeWidth = (if (isSelected) 3.2f else 2.4f) * density
  }

  canvas.drawPath(pinPath, fillPaint)
  canvas.drawPath(pinPath, strokePaint)

  val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = 0xFFFFFFFF.toInt()
    style = Paint.Style.FILL
  }
  canvas.drawCircle(cx, cy, radius * 0.56f, innerPaint)

  val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = fillColor
    textAlign = Paint.Align.CENTER
    textSize = radius * 0.68f
    isFakeBoldText = true
  }
  val yOffset = (textPaint.descent() + textPaint.ascent()) / 2f
  canvas.drawText(badgeText, cx, cy - yOffset, textPaint)

  return BitmapDrawable(context.resources, bitmap)
}

private fun createUserDotDrawable(context: Context): Drawable {
  val density = context.resources.displayMetrics.density
  val size = (28f * density).toInt().coerceAtLeast(1)
  val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)
  val c = size / 2f

  val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x444A89DC }
  val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
  val core = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF3E7BFA.toInt() }

  canvas.drawCircle(c, c, c, halo)
  canvas.drawCircle(c, c, size * 0.30f, border)
  canvas.drawCircle(c, c, size * 0.22f, core)
  return BitmapDrawable(context.resources, bitmap)
}

private fun createVetClinicButtonDrawable(
  context: Context,
  isSelected: Boolean,
): Drawable {
  val density = context.resources.displayMetrics.density
  val sizeDp = if (isSelected) 42f else 34f
  val size = (sizeDp * density).toInt().coerceAtLeast(1)
  val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)

  val center = size / 2f
  val radius = size * 0.41f

  // Soft drop shadow beneath the round white button
  val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = 0x30000000
    style = Paint.Style.FILL
  }
  canvas.drawCircle(center, center + 1.5f * density, radius, shadowPaint)

  // Round white button background
  val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = 0xFFFFFFFF.toInt()
    style = Paint.Style.FILL
  }
  canvas.drawCircle(center, center, radius, whitePaint)

  // Subtle border (or red emphasis ring when selected)
  val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = if (isSelected) 0xFFD93025.toInt() else 0xFFDCD0CA.toInt()
    style = Paint.Style.STROKE
    strokeWidth = (if (isSelected) 2.2f else 1.2f) * density
  }
  canvas.drawCircle(center, center, radius - borderPaint.strokeWidth / 2f, borderPaint)

  // Small crisp red medical cross inside the white circle
  val crossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = 0xFFD93025.toInt()
    style = Paint.Style.FILL
  }
  val armLength = radius * 1.05f
  val armThickness = radius * 0.34f
  val corner = armThickness * 0.28f

  // Horizontal bar
  canvas.drawRoundRect(
    center - armLength / 2f,
    center - armThickness / 2f,
    center + armLength / 2f,
    center + armThickness / 2f,
    corner,
    corner,
    crossPaint,
  )
  // Vertical bar
  canvas.drawRoundRect(
    center - armThickness / 2f,
    center - armLength / 2f,
    center + armThickness / 2f,
    center + armLength / 2f,
    corner,
    corner,
    crossPaint,
  )

  return BitmapDrawable(context.resources, bitmap)
}

@Composable
fun SafePetCommunityMap(
  posts: List<PetPost>,
  selectedPostId: String?,
  userLocation: GeoPointData?,
  cameraTarget: GeoPointData?,
  cameraMoveNonce: Int,
  onPostSelected: (PetPost) -> Unit,
  onMapTapBackground: () -> Unit,
  modifier: Modifier = Modifier,
  vetClinics: List<VetClinic> = emptyList(),
  selectedVetClinicId: String? = null,
  onVetClinicSelected: (VetClinic) -> Unit = {},
  onMapViewportChanged: (Double, Double) -> Unit = { _, _ -> },
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val currentOnPostSelected by rememberUpdatedState(onPostSelected)
  val currentOnMapTap by rememberUpdatedState(onMapTapBackground)
  val currentOnVetSelected by rememberUpdatedState(onVetClinicSelected)
  val currentOnViewportChanged by rememberUpdatedState(onMapViewportChanged)

  val mapHolder = remember { OsmdroidMapHolder() }
  val userDotDrawable = remember(context) { createUserDotDrawable(context) }
  val pinDrawableCache = remember(context) { mutableMapOf<String, Drawable>() }
  val vetButtonDefault = remember(context) { createVetClinicButtonDrawable(context, isSelected = false) }
  val vetButtonSelected = remember(context) { createVetClinicButtonDrawable(context, isSelected = true) }

  DisposableEffect(lifecycleOwner, mapHolder) {
    val observer = LifecycleEventObserver { _, event ->
      val map = mapHolder.mapView ?: return@LifecycleEventObserver
      if (mapHolder.isDetached) return@LifecycleEventObserver
      when (event) {
        Lifecycle.Event.ON_RESUME -> runCatching { map.onResume() }
        Lifecycle.Event.ON_PAUSE -> runCatching { map.onPause() }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  LaunchedEffect(cameraMoveNonce, cameraTarget) {
    val map = mapHolder.mapView ?: return@LaunchedEffect
    if (mapHolder.isDetached || cameraTarget == null) return@LaunchedEffect
    runCatching {
      map.controller.animateTo(GeoPoint(cameraTarget.latitude, cameraTarget.longitude))
      if (map.zoomLevelDouble < 14.5) {
        map.controller.setZoom(15.2)
      }
    }
  }

  AndroidView(
    factory = { ctx ->
      createSafeMapView(ctx).apply {
        controller.setZoom(13.8)
        val initialPoint =
          cameraTarget?.let { GeoPoint(it.latitude, it.longitude) }
            ?: userLocation?.let { GeoPoint(it.latitude, it.longitude) }
            ?: GeoPoint(-33.4372, -70.6506) // Santiago default until GPS resolves
        controller.setCenter(initialPoint)
        mapHolder.mapView = this
        mapHolder.isDetached = false
        mapHolder.lastPosts = null
        mapHolder.lastVetClinics = null
        addMapListener(object : MapListener {
          override fun onScroll(event: ScrollEvent?): Boolean {
            if (!mapHolder.isDetached) {
              val center = mapCenter
              currentOnViewportChanged(center.latitude, center.longitude)
            }
            return false
          }

          override fun onZoom(event: ZoomEvent?): Boolean {
            if (!mapHolder.isDetached) {
              val center = mapCenter
              currentOnViewportChanged(center.latitude, center.longitude)
            }
            return false
          }
        })
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
          runCatching { onResume() }
        }
      }
    },
    update = { map ->
      if (mapHolder.isDetached) return@AndroidView
      if (
        mapHolder.lastPosts == posts &&
        mapHolder.lastSelectedPostId == selectedPostId &&
        mapHolder.lastUserLocation == userLocation &&
        mapHolder.lastVetClinics == vetClinics &&
        mapHolder.lastSelectedVetClinicId == selectedVetClinicId
      ) {
        return@AndroidView
      }
      mapHolder.lastPosts = posts
      mapHolder.lastSelectedPostId = selectedPostId
      mapHolder.lastUserLocation = userLocation
      mapHolder.lastVetClinics = vetClinics
      mapHolder.lastSelectedVetClinicId = selectedVetClinicId

      map.overlays.clear()

      val eventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
        override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
          currentOnMapTap()
          return false
        }

        override fun longPressHelper(p: GeoPoint?): Boolean = false
      })
      map.overlays.add(eventsOverlay)

      // Veterinary clinics: white circular button with small red cross
      vetClinics.forEach { clinic ->
        val isVetSelected = clinic.id == selectedVetClinicId
        val vetMarker = Marker(map).apply {
          position = GeoPoint(clinic.latitude, clinic.longitude)
          setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
          icon = if (isVetSelected) vetButtonSelected else vetButtonDefault
          title = clinic.name
          setOnMarkerClickListener { _, _ ->
            currentOnVetSelected(clinic)
            true
          }
        }
        map.overlays.add(vetMarker)
      }

      userLocation?.let { loc ->
        val meMarker = Marker(map).apply {
          position = GeoPoint(loc.latitude, loc.longitude)
          setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
          icon = userDotDrawable
          title = "Tu ubicación actual"
          setOnMarkerClickListener { _, _ -> true }
        }
        map.overlays.add(meMarker)
      }

      posts.forEach { post ->
        val isSelected = post.id == selectedPostId
        val style = categoryStyle(post.postCategory, post.isResolved)
        val badge = when {
          post.isResolved -> "✓"
          post.postCategory == PostCategory.LOST -> "?"
          post.postCategory == PostCategory.FOUND -> "♥"
          else -> "!"
        }
        val cacheKey = "${post.postCategory.key}_${post.isResolved}_$isSelected"
        val pinIcon = pinDrawableCache.getOrPut(cacheKey) {
          createPinDrawable(
            context = context,
            fillColor = style.pinColorInt,
            strokeColor = style.pinStrokeColorInt,
            isSelected = isSelected,
            badgeText = badge,
          )
        }
        val marker = Marker(map).apply {
          position = GeoPoint(post.latitude, post.longitude)
          setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
          icon = pinIcon
          title = post.title
          setOnMarkerClickListener { _, _ ->
            currentOnPostSelected(post)
            true
          }
        }
        map.overlays.add(marker)
      }

      map.invalidate()
    },
    onRelease = { map ->
      mapHolder.isDetached = true
      if (mapHolder.mapView === map) {
        mapHolder.mapView = null
      }
      runCatching { map.onPause() }
      runCatching { map.onDetach() }
    },
    modifier = modifier.fillMaxSize(),
  )
}

@Composable
fun InteractivePinPickerMap(
  initialLatitude: Double,
  initialLongitude: Double,
  recenterNonce: Int,
  onCoordinatesChanged: (Double, Double) -> Unit,
  modifier: Modifier = Modifier,
) {
  val lifecycleOwner = LocalLifecycleOwner.current
  val currentCallback by rememberUpdatedState(onCoordinatesChanged)
  val mapHolder = remember { OsmdroidMapHolder() }

  DisposableEffect(lifecycleOwner, mapHolder) {
    val observer = LifecycleEventObserver { _, event ->
      val map = mapHolder.mapView ?: return@LifecycleEventObserver
      if (mapHolder.isDetached) return@LifecycleEventObserver
      when (event) {
        Lifecycle.Event.ON_RESUME -> runCatching { map.onResume() }
        Lifecycle.Event.ON_PAUSE -> runCatching { map.onPause() }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  LaunchedEffect(recenterNonce) {
    val map = mapHolder.mapView ?: return@LaunchedEffect
    if (recenterNonce > 0 && !mapHolder.isDetached) {
      runCatching {
        map.controller.animateTo(GeoPoint(initialLatitude, initialLongitude))
      }
    }
  }

  Box(modifier = modifier) {
    AndroidView(
      factory = { ctx ->
        createSafeMapView(ctx).apply {
          controller.setZoom(16.0)
          controller.setCenter(GeoPoint(initialLatitude, initialLongitude))

          val eventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
              if (p != null) {
                controller.animateTo(p)
                currentCallback(p.latitude, p.longitude)
              }
              return true
            }

            override fun longPressHelper(p: GeoPoint?): Boolean = false
          })
          overlays.add(eventsOverlay)

          addMapListener(object : MapListener {
            override fun onScroll(event: ScrollEvent?): Boolean {
              val center = mapCenter
              currentCallback(center.latitude, center.longitude)
              return false
            }

            override fun onZoom(event: ZoomEvent?): Boolean = false
          })

          mapHolder.mapView = this
          mapHolder.isDetached = false
          if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            runCatching { onResume() }
          }
        }
      },
      onRelease = { map ->
        mapHolder.isDetached = true
        if (mapHolder.mapView === map) {
          mapHolder.mapView = null
        }
        runCatching { map.onPause() }
        runCatching { map.onDetach() }
      },
      modifier = Modifier.fillMaxSize(),
    )

    // Centered floating crosshair pin
    Icon(
      imageVector = Icons.Rounded.LocationOn,
      contentDescription = "Pin de ubicación seleccionada",
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier
        .align(Alignment.Center)
        .offset(y = (-18).dp)
        .size(44.dp),
    )
    Icon(
      imageVector = Icons.Rounded.LocationOn,
      contentDescription = null,
      tint = Color.White.copy(alpha = 0.25f),
      modifier = Modifier
        .align(Alignment.Center)
        .offset(y = (-18).dp)
        .size(16.dp),
    )
  }
}
