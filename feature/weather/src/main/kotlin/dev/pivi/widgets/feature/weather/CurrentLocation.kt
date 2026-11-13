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

/**
 * One coarse fix while the app is open, named by the platform geocoder. The platform APIs are
 * enough for a single foreground read, so there is no Play Services location dependency, and no
 * background location permission (the place does not follow the phone).
 */
internal suspend fun currentLocation(context: Context): WeatherLocation? {
  val granted =
    context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
      PackageManager.PERMISSION_GRANTED
  if (!granted) return null
  val manager = context.getSystemService(LocationManager::class.java)
  val provider =
    if (manager.hasProvider(LocationManager.FUSED_PROVIDER)) LocationManager.FUSED_PROVIDER
    else LocationManager.NETWORK_PROVIDER
  val location =
    suspendCancellableCoroutine<Location?> { continuation ->
      val cancel = CancellationSignal()
      continuation.invokeOnCancellation { cancel.cancel() }
      manager.getCurrentLocation(provider, cancel, context.mainExecutor) { continuation.resume(it) }
    }
  return location?.let {
    WeatherLocation(
      placeName(context, it.latitude, it.longitude)
        ?: context.getString(R.string.weather_current_location),
      it.latitude,
      it.longitude,
    )
  }
}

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
