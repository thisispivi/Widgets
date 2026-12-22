package dev.pivi.widgets.feature.weather

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import dev.pivi.widgets.core.model.WeatherLocation
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One coarse fix, named by the platform geocoder. The platform APIs are enough for a single read,
 * so there is no Play Services location dependency. From a background refresh this needs background
 * location access; without it the platform returns nothing and the place stays. Coordinates are
 * rounded to about a kilometre, so moving around a city does not refetch. When the geocoder gives
 * no name, [known] lends its own if the phone has not moved.
 */
internal suspend fun currentLocation(
  context: Context,
  known: WeatherLocation? = null,
): WeatherLocation? {
  val granted =
    context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
      PackageManager.PERMISSION_GRANTED
  if (!granted) return null
  val manager = context.getSystemService(LocationManager::class.java)
  val provider =
    if (manager.hasProvider(LocationManager.FUSED_PROVIDER)) LocationManager.FUSED_PROVIDER
    else LocationManager.NETWORK_PROVIDER
  /*
   * A fresh fix can come back null (location off, no signal indoors) or never; the last fix any
   * provider has is close enough for a forecast.
   */
  val location =
    withTimeoutOrNull(FIX_TIMEOUT_MS) {
      suspendCancellableCoroutine<Location?> { continuation ->
        val cancel = CancellationSignal()
        continuation.invokeOnCancellation { cancel.cancel() }
        manager.getCurrentLocation(provider, cancel, context.mainExecutor) {
          continuation.resume(it)
        }
      }
    } ?: manager.getProviders(true).firstNotNullOfOrNull { manager.getLastKnownLocation(it) }
  val rounded = location?.let { round(it.latitude) to round(it.longitude) }
  return rounded?.let { (latitude, longitude) ->
    namedPlace(
      withTimeoutOrNull(GEOCODE_TIMEOUT_MS) { placeName(context, latitude, longitude) },
      latitude,
      longitude,
      known,
      context.getString(R.string.weather_current_location),
    )
  }
}

/** The place at the coordinates: [name], else [known]'s name when it is there, else [fallback]. */
internal fun namedPlace(
  name: String?,
  latitude: Double,
  longitude: Double,
  known: WeatherLocation?,
  fallback: String,
): WeatherLocation {
  val sameSpot = known?.takeIf { it.latitude == latitude && it.longitude == longitude }
  return WeatherLocation(name ?: sameSpot?.name ?: fallback, latitude, longitude)
}

private const val FIX_TIMEOUT_MS = 10_000L
private const val GEOCODE_TIMEOUT_MS = 5_000L
private const val ROUNDING = 100.0

private fun round(degrees: Double): Double = kotlin.math.round(degrees * ROUNDING) / ROUNDING

private suspend fun placeName(context: Context, latitude: Double, longitude: Double): String? =
  suspendCancellableCoroutine { continuation ->
    Geocoder(context)
      .getFromLocation(
        latitude,
        longitude,
        1,
        object : Geocoder.GeocodeListener {
          override fun onGeocode(addresses: MutableList<android.location.Address>) {
            val address = addresses.firstOrNull()
            continuation.resume(address?.locality ?: address?.subAdminArea)
          }

          override fun onError(errorMessage: String?) {
            continuation.resume(null)
          }
        },
      )
  }
