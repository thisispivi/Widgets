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
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.feature.calendar.CalendarRepository
import dev.pivi.widgets.feature.health.HealthAccess
import dev.pivi.widgets.feature.health.HealthRepository
import dev.pivi.widgets.feature.smarthome.BridgeAccess
import dev.pivi.widgets.feature.smarthome.LightRepository
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * Every background job the app runs, in one place, so the battery cost is readable at a glance:
 * - hourly, on network: weather, the light, the health totals and the inboxes;
 * - every 15 minutes, on Wi-Fi, once paired: the light's state, so a switch from the Hue remote or
 *   app shows up (the bridge cannot push to a widget, and 15 minutes is WorkManager's minimum);
 * - calendar: a content-URI trigger on events and instances, re-armed after each run;
 * - just after midnight: "today" moves on the calendar and the agenda;
 * - every 30 minutes, once access is granted: the health totals;
 * - every 15 minutes, on network, while a Google account is linked: the inboxes, so new mail shows
 *   up about as soon as in Gmail's own widget (15 minutes is WorkManager's minimum).
 */
@Singleton
public class RefreshScheduler
@Inject
constructor(
  @param:ApplicationContext private val context: Context,
  private val calendar: CalendarRepository,
  private val health: HealthRepository,
  private val light: LightRepository,
  private val settings: SettingsRepository,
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
    if (health.access() == HealthAccess.Granted) {
      workManager.enqueueUniquePeriodicWork(
        HEALTH,
        ExistingPeriodicWorkPolicy.KEEP,
        PeriodicWorkRequestBuilder<HealthRefreshWorker>(HEALTH_MINUTES, TimeUnit.MINUTES).build(),
      )
    } else {
      workManager.cancelUniqueWork(HEALTH)
    }
    if (settings.settings.first().mailAccounts.isNotEmpty()) {
      workManager.enqueueUniquePeriodicWork(
        MAIL,
        ExistingPeriodicWorkPolicy.KEEP,
        PeriodicWorkRequestBuilder<MailRefreshWorker>(MAIL_MINUTES, TimeUnit.MINUTES)
          .setConstraints(networkConstraint)
          .build(),
      )
    } else {
      workManager.cancelUniqueWork(MAIL)
    }
    /* A request to the bridge on the home network: unmetered, so it never runs on mobile data. */
    if (light.access() == BridgeAccess.Paired) {
      workManager.enqueueUniquePeriodicWork(
        LIGHT,
        ExistingPeriodicWorkPolicy.KEEP,
        PeriodicWorkRequestBuilder<LightRefreshWorker>(LIGHT_MINUTES, TimeUnit.MINUTES)
          .setConstraints(
            Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build()
          )
          .build(),
      )
    } else {
      workManager.cancelUniqueWork(LIGHT)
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

  /**
   * Arms the calendar-change job. A content-URI trigger fires once, so each run re-arms the next
   * one; APPEND_OR_REPLACE queues it behind the running worker instead of cancelling it.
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

  /**
   * Times the job for one minute past the next midnight in the clock's zone; a new zone or clock
   * re-times it with REPLACE.
   */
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
    const val LIGHT = "refresh-light"
    const val LIGHT_MINUTES = 15L
    const val MAIL = "refresh-mail"
    const val MAIL_MINUTES = 15L
    val networkConstraint =
      Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
  }
}
