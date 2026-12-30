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
import com.example.ui.theme.LocalIsDarkTheme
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
  var centeredOnUser: Boolean = false,
  var isDetached: Boolean = false,
  var lastPosts: List<PetPost>? = null,
  var lastSelectedPostId: String? = null,
  var lastUserLocation: GeoPointData? = null,
  var lastVetClinics: List<VetClinic>? = null,
  var lastSelectedVetClinicId: String? = null,
  var lastDarkTheme: Boolean? = null,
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

private fun createSafeMapView(context: Context, darkTheme: Boolean): MapView {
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
    // Agranda calles y nombres según la pantalla; sin esto se ven diminutos y el área parece enorme.
    setTilesScaleFactor((appCtx.resources.displayMetrics.density * 0.65f).coerceIn(1f, 2f))
    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
    applyMapThemeStyle(this, darkTheme)
  }
}

internal fun applyMapThemeStyle(map: MapView, darkTheme: Boolean) {
  val bgColor = if (darkTheme) 0xFF3A475E.toInt() else 0xFFF3F1EA.toInt()
  val gridLineColor = if (darkTheme) 0xFF465470.toInt() else 0xFFEAE7DF.toInt()
  val filter = if (darkTheme) NightBlueTileFilter else GoogleMapsLightTileFilter
  map.setBackgroundColor(bgColor)
  map.overlayManager.tilesOverlay.apply {
    loadingBackgroundColor = bgColor
    loadingLineColor = gridLineColor
    setColorFilter(filter)
  }
  map.invalidate()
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

internal fun buildNightMapColorMatrix(): ColorMatrix {
  val desaturate = ColorMatrix().apply { setSaturation(0.30f) }
  // Invierte el mapa claro hacia un azul noche suave, sin llegar a negro.
  val nightInvert = ColorMatrix(
    floatArrayOf(
      -0.64f, 0f, 0f, 0f, 212f,
      0f, -0.64f, 0f, 0f, 224f,
      0f, 0f, -0.64f, 0f, 244f,
      0f, 0f, 0f, 1f, 0f,
    )
  )
  desaturate.postConcat(nightInvert)
  return desaturate
}

private val NightBlueTileFilter: ColorMatrixColorFilter by lazy {
  ColorMatrixColorFilter(buildNightMapColorMatrix())
}

internal const val DEFAULT_COMMUNITY_MAP_ZOOM = 17.0

internal data class SolidPinSpec(
  val fillColorInt: Int,
  val borderColorInt: Int,
  val symbolColorInt: Int,
  val symbolKind: PinSymbolKind,
)

internal enum class PinSymbolKind {
  PAW,
  SEARCH,
  HEART,
  EXCLAMATION,
  CHECK,
}

internal fun solidPinSpecFor(category: PostCategory, isResolved: Boolean): SolidPinSpec {
  if (isResolved) {
    return SolidPinSpec(
      fillColorInt = 0xFF8A74B8.toInt(),
      borderColorInt = 0xFFFFFFFF.toInt(),
      symbolColorInt = 0xFFFFFFFF.toInt(),
      symbolKind = PinSymbolKind.CHECK,
    )
  }
  return when (category) {
    PostCategory.LOST -> SolidPinSpec(
      fillColorInt = 0xFFE3A12B.toInt(),
      borderColorInt = 0xFFFFFFFF.toInt(),
      symbolColorInt = 0xFF2F2522.toInt(),
      symbolKind = PinSymbolKind.SEARCH,
    )
    PostCategory.FOUND -> SolidPinSpec(
      fillColorInt = 0xFF2E9E5B.toInt(),
      borderColorInt = 0xFFFFFFFF.toInt(),
      symbolColorInt = 0xFFFFFFFF.toInt(),
      symbolKind = PinSymbolKind.HEART,
    )
    PostCategory.ABUSE -> SolidPinSpec(
      fillColorInt = 0xFFA83B68.toInt(),
      borderColorInt = 0xFFFFFFFF.toInt(),
      symbolColorInt = 0xFFFFFFFF.toInt(),
      symbolKind = PinSymbolKind.EXCLAMATION,
    )
  }
}

internal fun createSolidCategoryPinBitmap(
  density: Float,
  category: PostCategory,
  isResolved: Boolean,
  isSelected: Boolean,
): Bitmap {
  val spec = solidPinSpecFor(category, isResolved)
  val sizeDp = if (isSelected) 46f else 38f
  val w = (sizeDp * density).toInt().coerceAtLeast(1)
  val cx = w / 2f
  val radius = w * 0.40f
  val cy = radius + 3.5f * density
  val tipDistance = radius * 1.52f
  val tipY = cy + tipDistance
  val h = (tipY + 5f * density).toInt().coerceAtLeast(1)

  val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)

  // Subtle drop shadow underneath the pin tip
  val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = 0x36000000
    style = Paint.Style.FILL
  }
  canvas.drawOval(
    cx - radius * 0.42f,
    tipY - 1.5f * density,
    cx + radius * 0.42f,
    tipY + 3.2f * density,
    shadowPaint,
  )

  // Single watertight tangent-joined teardrop pin contour (no internal overlaps or transparent gaps)
  val cosTheta = (radius / tipDistance).coerceIn(-0.99f, 0.99f)
  val thetaDeg = Math.toDegrees(kotlin.math.acos(cosTheta.toDouble())).toFloat()
  val ovalRect = android.graphics.RectF(cx - radius, cy - radius, cx + radius, cy + radius)
  val pinPath = Path().apply {
    arcTo(ovalRect, 90f + thetaDeg, 360f - 2f * thetaDeg, true)
    lineTo(cx, tipY)
    close()
  }

  val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = spec.fillColorInt
    style = Paint.Style.FILL
  }
  val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = spec.borderColorInt
    style = Paint.Style.STROKE
    strokeJoin = Paint.Join.ROUND
    strokeWidth = (if (isSelected) 2.8f else 2.0f) * density
  }

  canvas.drawPath(pinPath, fillPaint)
  canvas.drawPath(pinPath, strokePaint)

  val symbolPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = spec.symbolColorInt
    style = Paint.Style.FILL
  }

  when (spec.symbolKind) {
    PinSymbolKind.PAW -> drawPawSymbol(canvas, cx, cy, radius, symbolPaint)
    PinSymbolKind.SEARCH -> drawSearchSymbol(canvas, cx, cy, radius, spec.symbolColorInt)
    PinSymbolKind.HEART -> drawHeartSymbol(canvas, cx, cy, radius, symbolPaint)
    PinSymbolKind.EXCLAMATION -> drawExclamationSymbol(canvas, cx, cy, radius, symbolPaint)
    PinSymbolKind.CHECK -> drawCheckSymbol(canvas, cx, cy, radius, spec.symbolColorInt)
  }

  return bitmap
}

private fun drawPawSymbol(
  canvas: Canvas,
  cx: Float,
  cy: Float,
  radius: Float,
  paint: Paint,
) {
  // Main palmar pad: wide rounded cushion + gentle top dome
  val padRect = android.graphics.RectF(
    cx - radius * 0.25f,
    cy - radius * 0.01f,
    cx + radius * 0.25f,
    cy + radius * 0.34f,
  )
  canvas.drawOval(padRect, paint)
  canvas.drawCircle(cx, cy + radius * 0.07f, radius * 0.145f, paint)

  // Four toe beans arranged cleanly in an arc above the main pad
  val toes = listOf(
    Triple(-0.33f, -0.05f, -22f),
    Triple(-0.125f, -0.27f, -8f),
    Triple(0.125f, -0.27f, 8f),
    Triple(0.33f, -0.05f, 22f),
  )
  toes.forEach { (dx, dy, angleDeg) ->
    val tx = cx + radius * dx
    val ty = cy + radius * dy
    val rx = radius * if (kotlin.math.abs(dx) < 0.2f) 0.095f else 0.088f
    val ry = radius * if (kotlin.math.abs(dx) < 0.2f) 0.135f else 0.12f
    canvas.save()
    canvas.rotate(angleDeg, tx, ty)
    canvas.drawOval(tx - rx, ty - ry, tx + rx, ty + ry, paint)
    canvas.restore()
  }
}

private fun drawSearchSymbol(
  canvas: Canvas,
  cx: Float,
  cy: Float,
  radius: Float,
  colorInt: Int,
) {
  val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = colorInt
    style = Paint.Style.STROKE
    strokeWidth = radius * 0.17f
    strokeCap = Paint.Cap.ROUND
  }
  canvas.drawCircle(cx - radius * 0.08f, cy - radius * 0.08f, radius * 0.27f, paint)
  canvas.drawLine(cx + radius * 0.12f, cy + radius * 0.12f, cx + radius * 0.37f, cy + radius * 0.37f, paint)
}

private fun drawHeartSymbol(
  canvas: Canvas,
  cx: Float,
  cy: Float,
  radius: Float,
  paint: Paint,
) {
  val heart = Path().apply {
    moveTo(cx, cy + radius * 0.42f)
    cubicTo(cx - radius * 0.66f, cy - radius * 0.02f, cx - radius * 0.40f, cy - radius * 0.54f, cx, cy - radius * 0.20f)
    cubicTo(cx + radius * 0.40f, cy - radius * 0.54f, cx + radius * 0.66f, cy - radius * 0.02f, cx, cy + radius * 0.42f)
    close()
  }
  canvas.drawPath(heart, paint)
}

private fun drawExclamationSymbol(
  canvas: Canvas,
  cx: Float,
  cy: Float,
  radius: Float,
  paint: Paint,
) {
  val barHalfW = radius * 0.12f
  val barRect = android.graphics.RectF(
    cx - barHalfW,
    cy - radius * 0.43f,
    cx + barHalfW,
    cy + radius * 0.11f,
  )
  canvas.drawRoundRect(barRect, barHalfW, barHalfW, paint)
  canvas.drawCircle(cx, cy + radius * 0.32f, radius * 0.12f, paint)
}

private fun drawCheckSymbol(
  canvas: Canvas,
  cx: Float,
  cy: Float,
  radius: Float,
  colorInt: Int,
) {
  val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = colorInt
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
    strokeWidth = radius * 0.20f
  }
  val path = Path().apply {
    moveTo(cx - radius * 0.28f, cy + radius * 0.02f)
    lineTo(cx - radius * 0.05f, cy + radius * 0.24f)
    lineTo(cx + radius * 0.32f, cy - radius * 0.20f)
  }
  canvas.drawPath(path, checkPaint)
}

private fun createPinDrawable(
  context: Context,
  category: PostCategory,
  isResolved: Boolean,
  isSelected: Boolean,
): Drawable {
  val bitmap = createSolidCategoryPinBitmap(
    density = context.resources.displayMetrics.density,
    category = category,
    isResolved = isResolved,
    isSelected = isSelected,
  )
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
  darkTheme: Boolean = LocalIsDarkTheme.current,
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
      if (map.zoomLevelDouble < DEFAULT_COMMUNITY_MAP_ZOOM) {
        map.controller.setZoom(DEFAULT_COMMUNITY_MAP_ZOOM)
      }
    }
  }

  AndroidView(
    factory = { ctx ->
      createSafeMapView(ctx, darkTheme).apply {
        controller.setZoom(DEFAULT_COMMUNITY_MAP_ZOOM)
        val initialPoint =
          cameraTarget?.let { GeoPoint(it.latitude, it.longitude) }
            ?: userLocation?.let { GeoPoint(it.latitude, it.longitude) }
            ?: GeoPoint(-33.4372, -70.6506) // Santiago default until GPS resolves
        controller.setCenter(initialPoint)
        mapHolder.centeredOnUser = cameraTarget != null || userLocation != null
        mapHolder.mapView = this
        mapHolder.isDetached = false
        mapHolder.lastPosts = null
        mapHolder.lastVetClinics = null
        mapHolder.lastDarkTheme = darkTheme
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
      if (mapHolder.lastDarkTheme != darkTheme) {
        mapHolder.lastDarkTheme = darkTheme
        applyMapThemeStyle(map, darkTheme)
      }
      if (!mapHolder.centeredOnUser && userLocation != null) {
        mapHolder.centeredOnUser = true
        map.controller.setCenter(GeoPoint(userLocation.latitude, userLocation.longitude))
      }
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
        val cacheKey = "${post.postCategory.key}_${post.isResolved}_$isSelected"
        val pinIcon = pinDrawableCache.getOrPut(cacheKey) {
          createPinDrawable(
            context = context,
            category = post.postCategory,
            isResolved = post.isResolved,
            isSelected = isSelected,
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
  darkTheme: Boolean = LocalIsDarkTheme.current,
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
        createSafeMapView(ctx, darkTheme).apply {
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
          mapHolder.lastDarkTheme = darkTheme
          if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            runCatching { onResume() }
          }
        }
      },
      update = { map ->
        if (!mapHolder.isDetached && mapHolder.lastDarkTheme != darkTheme) {
          mapHolder.lastDarkTheme = darkTheme
          applyMapThemeStyle(map, darkTheme)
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
