package com.example.util

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.os.Build
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPointData(
  val latitude: Double,
  val longitude: Double,
  val label: String = "",
)

object LocationHelper {

  @SuppressLint("MissingPermission")
  suspend fun getCurrentLocation(context: Context): Location? {
    return try {
      val client = LocationServices.getFusedLocationProviderClient(context)
      val cts = CancellationTokenSource()
      val fresh =
        client
          .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
          .await()
      fresh ?: client.lastLocation.await()
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      null
    }
  }

  suspend fun reverseGeocodeLabel(
    context: Context,
    latitude: Double,
    longitude: Double,
  ): String {
    val fallback = String.format(Locale.US, "%.4f, %.4f", latitude, longitude)
    if (!Geocoder.isPresent()) return fallback
    return try {
      val geocoder = Geocoder(context, Locale.getDefault())
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        suspendCancellableCoroutine { cont ->
          geocoder.getFromLocation(
            latitude,
            longitude,
            1,
            object : Geocoder.GeocodeListener {
              override fun onGeocode(addresses: MutableList<android.location.Address>) {
                val formatted = addresses.firstOrNull()?.let { addr ->
                  listOfNotNull(
                    addr.thoroughfare?.let { street ->
                      val num = addr.subThoroughfare
                      if (!num.isNullOrBlank()) "$street $num" else street
                    },
                    addr.subLocality ?: addr.locality,
                  ).distinct().joinToString(", ")
                }
                if (cont.isActive) {
                  cont.resume(formatted?.takeIf { it.isNotBlank() } ?: fallback)
                }
              }

              override fun onError(errorMessage: String?) {
                if (cont.isActive) {
                  cont.resume(fallback)
                }
              }
            },
          )
        }
      } else {
        withContext(Dispatchers.IO) {
          @Suppress("DEPRECATION")
          val addresses = geocoder.getFromLocation(latitude, longitude, 1)
          val formatted = addresses?.firstOrNull()?.let { addr ->
            listOfNotNull(
              addr.thoroughfare?.let { street ->
                val num = addr.subThoroughfare
                if (!num.isNullOrBlank()) "$street $num" else street
              },
              addr.subLocality ?: addr.locality,
            ).distinct().joinToString(", ")
          }
          formatted?.takeIf { it.isNotBlank() } ?: fallback
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      fallback
    }
  }

  suspend fun forwardGeocodeAddress(
    context: Context,
    query: String,
    biasCountry: String = "Chile",
  ): GeoPointData? {
    val cleanQuery = query.trim()
    if (cleanQuery.length < 4 || !Geocoder.isPresent()) return null
    val fullQuery = if (cleanQuery.contains(biasCountry, ignoreCase = true)) {
      cleanQuery
    } else {
      "$cleanQuery, $biasCountry"
    }
    return try {
      val geocoder = Geocoder(context, Locale.getDefault())
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        suspendCancellableCoroutine { cont ->
          geocoder.getFromLocationName(
            fullQuery,
            1,
            object : Geocoder.GeocodeListener {
              override fun onGeocode(addresses: MutableList<android.location.Address>) {
                val addr = addresses.firstOrNull()
                if (cont.isActive) {
                  cont.resume(
                    addr?.let {
                      GeoPointData(it.latitude, it.longitude, cleanQuery)
                    }
                  )
                }
              }

              override fun onError(errorMessage: String?) {
                if (cont.isActive) cont.resume(null)
              }
            },
          )
        }
      } else {
        withContext(Dispatchers.IO) {
          @Suppress("DEPRECATION")
          val addresses = geocoder.getFromLocationName(fullQuery, 1)
          addresses?.firstOrNull()?.let {
            GeoPointData(it.latitude, it.longitude, cleanQuery)
          }
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      null
    }
  }

  fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val earthRadiusKm = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a =
      sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return earthRadiusKm * c
  }

  fun formatDistance(km: Double): String {
    return if (km < 1.0) {
      val meters = (km * 1000).toInt().coerceAtLeast(10)
      "A $meters m"
    } else {
      String.format(Locale.getDefault(), "A %.1f km", km)
    }
  }
}
