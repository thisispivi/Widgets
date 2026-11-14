package dev.pivi.widgets.feature.health

import android.app.Activity
import java.time.LocalDateTime
import javax.inject.Inject

/**
 * The build without the Samsung Health Data SDK (CI, and any checkout without the download): it
 * reports the SDK as missing, so the accounts screen says what to do.
 */
internal class SamsungHealthSource @Inject constructor() : HealthSource {
  override suspend fun access(): HealthAccess = HealthAccess.SdkMissing

  override suspend fun requestAccess(activity: Activity) = Unit

  override suspend fun disconnect(activity: Activity) = Unit

  override suspend fun totals(from: LocalDateTime, to: LocalDateTime): HealthTotals =
    error("No Samsung Health Data SDK in this build")
}
