package dev.pivi.widgets.refresh

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dev.pivi.widgets.feature.calendar.CalendarRepository
import dev.pivi.widgets.feature.health.HealthRepository
import dev.pivi.widgets.feature.mail.MailRepository
import dev.pivi.widgets.feature.smarthome.LightRepository
import dev.pivi.widgets.feature.weather.WeatherRepository
import dev.pivi.widgets.widgets.WidgetRefresher

/*
 * The workers live in the app, not in the features: they refresh features and redraw the widget,
 * and a feature cannot call another feature or the app.
 *
 * A periodic worker redraws only when its data changed. A redraw is a Glance session, itself a job
 * of about 45 seconds, and Android gives an app it sees as idle (a widget app always looks idle)
 * minutes of job time per hours or per day. Redrawing every 15 minutes regardless spent that quota,
 * after which even a tap's redraw waited, and the widget froze until the app was opened.
 */

/**
 * Weather, then the light's state, health and mail, so opening the app shows everything fresh. A
 * failed fetch is not retried: the widget keeps the last snapshot and the next run tries again.
 */
@HiltWorker
internal class HourlyRefreshWorker
@AssistedInject
constructor(
  @Assisted context: Context,
  @Assisted params: WorkerParameters,
  private val weather: WeatherRepository,
  private val health: HealthRepository,
  private val light: LightRepository,
  private val mail: MailRepository,
  private val refresher: WidgetRefresher,
) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    /* The weather's age is on the widget, so the hourly run always redraws. */
    weather.refresh()
    light.refresh()
    health.refresh()
    if (mail.refresh()) refresher.refresh()
    return Result.success()
  }
}

/** A calendar changed: re-read the shown months, redraw, and re-arm the trigger. */
@HiltWorker
internal class CalendarChangeWorker
@AssistedInject
constructor(
  @Assisted context: Context,
  @Assisted params: WorkerParameters,
  private val calendar: CalendarRepository,
  private val refresher: WidgetRefresher,
  private val scheduler: RefreshScheduler,
) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    calendar.invalidate()
    refresher.refresh()
    if (calendar.hasPermission()) scheduler.scheduleCalendarTrigger()
    return Result.success()
  }
}

/** Midnight: "today" moves, so the grid and the agenda redraw; then the next midnight. */
@HiltWorker
internal class MidnightWorker
@AssistedInject
constructor(
  @Assisted context: Context,
  @Assisted params: WorkerParameters,
  private val calendar: CalendarRepository,
  private val refresher: WidgetRefresher,
  private val scheduler: RefreshScheduler,
) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    calendar.invalidate()
    refresher.refresh()
    scheduler.scheduleMidnight()
    return Result.success()
  }
}

/** Today's health totals, every 30 minutes while background access is granted. */
@HiltWorker
internal class HealthRefreshWorker
@AssistedInject
constructor(
  @Assisted context: Context,
  @Assisted params: WorkerParameters,
  private val health: HealthRepository,
  private val refresher: WidgetRefresher,
) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    if (health.refresh().getOrDefault(false)) refresher.refresh()
    return Result.success()
  }
}

/** The linked inboxes every 15 minutes, so new mail reaches the widget about as Gmail's does. */
@HiltWorker
internal class MailRefreshWorker
@AssistedInject
constructor(
  @Assisted context: Context,
  @Assisted params: WorkerParameters,
  private val mail: MailRepository,
  private val refresher: WidgetRefresher,
) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    mail.refresh()
    refresher.refresh()
    return Result.success()
  }
}

/** The light's state every 15 minutes, so a switch from the Hue remote reaches the widget. */
@HiltWorker
internal class LightRefreshWorker
@AssistedInject
constructor(
  @Assisted context: Context,
  @Assisted params: WorkerParameters,
  private val light: LightRepository,
  private val refresher: WidgetRefresher,
) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    if (light.refresh()) refresher.refresh()
    return Result.success()
  }
}
