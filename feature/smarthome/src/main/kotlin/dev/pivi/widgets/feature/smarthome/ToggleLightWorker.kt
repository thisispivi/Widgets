package dev.pivi.widgets.feature.smarthome

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dev.pivi.widgets.core.common.RefreshWidgets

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
    light.toggle()
    refreshWidgets.refresh()
    return Result.success()
  }

  companion object {
    private const val NAME = "toggle-light"

    /*
     * Each tap toggles once: APPEND queues a second tap behind the first instead of replacing it.
     * Without expedited quota left the job still runs, as soon as the system allows.
     */
    /** Queues one switch of the light. */
    fun enqueue(context: Context) {
      WorkManager.getInstance(context)
        .enqueueUniqueWork(
          NAME,
          ExistingWorkPolicy.APPEND_OR_REPLACE,
          OneTimeWorkRequestBuilder<ToggleLightWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setConstraints(
              Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .build(),
        )
    }
  }
}
