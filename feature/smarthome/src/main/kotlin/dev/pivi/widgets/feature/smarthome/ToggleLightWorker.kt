package dev.pivi.widgets.feature.smarthome

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dev.pivi.widgets.core.common.RefreshWidgets
import java.time.Instant

/**
 * Sends a widget tap's switch to the Hue Bridge, then redraws. An expedited job starts at once and,
 * unlike the tap's broadcast, keeps network access while the app is in the background. It lives in
 * this feature, not with the app's workers, because the tap that enqueues it is here and it only
 * touches the light.
 */
@HiltWorker
internal class ToggleLightWorker
@AssistedInject
constructor(
  @Assisted context: Context,
  @Assisted params: WorkerParameters,
  private val light: LightRepository,
  private val refreshWidgets: RefreshWidgets,
) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    /* A job queued by a build before taps carried their target has none: just redraw. */
    val tap = inputData.tap()
    if (tap != null) light.toggle(tap) else light.refresh()
    refreshWidgets.refresh()
    return Result.success()
  }

  companion object {
    private const val NAME = "toggle-light"
    private const val DEVICE = "device"
    private const val BRIDGE = "bridge"
    private const val PIN = "pin"
    private const val AT = "at"

    private fun Data.tap(): Tap? {
      val device = getString(DEVICE) ?: return null
      val bridge = getString(BRIDGE) ?: return null
      val pin = getString(PIN) ?: return null
      val at = getLong(AT, -1).takeIf { it >= 0 } ?: return null
      return Tap(device, bridge, pin, Instant.ofEpochMilli(at))
    }

    /*
     * Each tap toggles once: APPEND queues a second tap behind the first instead of replacing it.
     * Without expedited quota left the job still runs, as soon as the system allows.
     */
    /** Queues one switch of the light the owner tapped. */
    fun enqueue(context: Context, tap: Tap) {
      WorkManager.getInstance(context)
        .enqueueUniqueWork(
          NAME,
          ExistingWorkPolicy.APPEND_OR_REPLACE,
          OneTimeWorkRequestBuilder<ToggleLightWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setInputData(
              workDataOf(
                DEVICE to tap.deviceId,
                BRIDGE to tap.bridgeId,
                PIN to tap.pin,
                AT to tap.at.toEpochMilli(),
              )
            )
            .setConstraints(
              Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .build(),
        )
    }
  }
}
