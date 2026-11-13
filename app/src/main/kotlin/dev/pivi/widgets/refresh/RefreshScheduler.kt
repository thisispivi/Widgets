package dev.pivi.widgets.refresh

import android.content.Context
import android.provider.CalendarContract
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.feature.calendar.CalendarRepository
import dev.pivi.widgets.feature.health.HealthAccess
import dev.pivi.widgets.feature.health.HealthRepository
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Every background job the app runs, in one place, so the battery cost is readable at a glance:
 * - hourly, on network: weather and the light's state;
 * - calendar: a content-URI trigger on events and instances, re-armed after each run;
 * - just after midnight: "today" moves on the calendar and the hourly strip;
 * - every 30 minutes, only with background access: Health Connect totals.
 *
 * Alarms are not jobs: `AlarmManager` owns them in the alarms feature.
 */
@Singleton
public class RefreshScheduler
@Inject
constructor(
  @param:ApplicationContext private val context: Context,
  private val calendar: CalendarRepository,
  private val health: HealthRepository,
  private val clock: Clock,
) {
  private val workManager
    get() = WorkManager.getInstance(context)

  /** Schedules every job whose permission is granted. Safe to call again after a grant. */
  public suspend fun scheduleAll() {
    workManager.enqueueUniquePeriodicWork(
      HOURLY,
      ExistingPeriodicWorkPolicy.KEEP,
      PeriodicWorkRequestBuilder<HourlyRefreshWorker>(1, TimeUnit.HOURS)
        .setConstraints(networkConstraint)
        .build(),
    )
    if (calendar.hasPermission()) scheduleCalendarTrigger(ExistingWorkPolicy.KEEP)
    scheduleMidnight(ExistingWorkPolicy.KEEP)
    /* Samsung Health syncs to Health Connect with a delay, so 30 minutes loses nothing. */
    if (health.access() == HealthAccess.Full) {
      workManager.enqueueUniquePeriodicWork(
        HEALTH,
        ExistingPeriodicWorkPolicy.KEEP,
        PeriodicWorkRequestBuilder<HealthRefreshWorker>(HEALTH_MINUTES, TimeUnit.MINUTES).build(),
      )
    } else {
      workManager.cancelUniqueWork(HEALTH)
    }
  }

  /** Runs the hourly job once now, for when the owner opens the app or changes a setting. */
  public fun refreshNow() {
    workManager.enqueueUniqueWork(
      NOW,
      ExistingWorkPolicy.REPLACE,
      OneTimeWorkRequestBuilder<HourlyRefreshWorker>().setConstraints(networkConstraint).build(),
    )
  }

  /*
   * A content-URI trigger fires once, so each run re-arms the next one. APPEND_OR_REPLACE queues
   * it behind the running worker instead of cancelling it.
   */
  internal fun scheduleCalendarTrigger(
    policy: ExistingWorkPolicy = ExistingWorkPolicy.APPEND_OR_REPLACE
  ) {
    val constraints =
      Constraints.Builder()
        .addContentUriTrigger(CalendarContract.Events.CONTENT_URI, true)
        .addContentUriTrigger(CalendarContract.Instances.CONTENT_URI, true)
        .build()
    workManager.enqueueUniqueWork(
      CALENDAR,
      policy,
      OneTimeWorkRequestBuilder<CalendarChangeWorker>().setConstraints(constraints).build(),
    )
  }

  internal fun scheduleMidnight(policy: ExistingWorkPolicy = ExistingWorkPolicy.APPEND_OR_REPLACE) {
    val nextMidnight = LocalDate.now(clock).plusDays(1).atStartOfDay(clock.zone).plusMinutes(1)
    val delay = Duration.between(clock.instant(), nextMidnight.toInstant())
    workManager.enqueueUniqueWork(
      MIDNIGHT,
      policy,
      OneTimeWorkRequestBuilder<MidnightWorker>().setInitialDelay(delay).build(),
    )
  }

  private companion object {
    const val HOURLY = "refresh-hourly"
    const val NOW = "refresh-now"
    const val CALENDAR = "refresh-calendar"
    const val MIDNIGHT = "refresh-midnight"
    const val HEALTH = "refresh-health"
    const val HEALTH_MINUTES = 30L
    val networkConstraint =
      Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
  }
}
