package dev.pivi.widgets.feature.alarms

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.core.model.DeepLinks
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import java.time.Clock
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Why an alarm could fail to ring; onboarding shows each as a blocking item. */
public enum class AlarmBlocker {
  /** Notifications are off, so the ringing notification and its buttons cannot show. */
  Notifications,

  /** Full-screen intents are off (Android 14+), so the alarm cannot cover the lock screen. */
  FullScreen,

  /** Exact alarms are off. `USE_EXACT_ALARM` grants them, so this only shows on a broken build. */
  ExactAlarms,
}

/**
 * The app's alarms: Room for storage, `AlarmManager.setAlarmClock` for ringing. Every write
 * reschedules, so the stored alarms and the scheduled ones cannot drift apart.
 */
@Singleton
public class AlarmRepository
@Inject
internal constructor(
  @param:ApplicationContext private val context: Context,
  private val dao: AlarmDao,
  private val clock: Clock,
) {
  private val alarmManager = context.getSystemService(AlarmManager::class.java)
  private val checks = MutableStateFlow(0)

  /** Every alarm, by time of day. */
  public val alarms: Flow<List<Alarm>> = dao.observeAll().map { rows -> rows.map { it.toAlarm() } }

  /** What the widget's alarm section renders. */
  public val widgetState: Flow<SectionState<List<AlarmSlot>>> =
    combine(alarms, checks) { alarms, _ ->
      if (blockers().isNotEmpty()) SectionState.NeedsSetup(Section.Alarms)
      else SectionState.Ready(widgetSlots(alarms, ZonedDateTime.now(clock)))
    }

  /** What could stop an alarm from ringing right now. */
  public fun blockers(): Set<AlarmBlocker> = buildSet {
    val notifications =
      context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    if (!notifications) add(AlarmBlocker.Notifications)
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
        !context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
    ) {
      add(AlarmBlocker.FullScreen)
    }
    if (!alarmManager.canScheduleExactAlarms()) add(AlarmBlocker.ExactAlarms)
  }

  /** Re-reads [blockers] for the widget after the owner changed a permission. */
  public fun recheck() {
    checks.update { it + 1 }
  }

  /** One alarm, or `null` if it was deleted. */
  public suspend fun get(id: Long): Alarm? = dao.get(id)?.toAlarm()

  /** Saves [alarm] (new when its id is 0) and schedules it; returns its id. */
  public suspend fun save(alarm: Alarm): Long {
    val id = dao.upsert(AlarmEntity.from(alarm.copy(snoozedUntil = null)))
    val savedId = if (alarm.id == 0L) id else alarm.id
    get(savedId)?.let(::schedule)
    return savedId
  }

  /** Deletes the alarm and cancels it. */
  public suspend fun delete(id: Long) {
    dao.delete(id)
    alarmManager.cancel(ringIntent(id))
  }

  /** Turns the alarm on or off from the widget or the list. */
  public suspend fun setEnabled(id: Long, enabled: Boolean) {
    val alarm = get(id) ?: return
    save(alarm.copy(enabled = enabled))
  }

  /** Re-registers every alarm: after boot, a clock or zone change, or an app update. */
  public suspend fun rescheduleAll() {
    dao.all().forEach { schedule(it.toAlarm()) }
  }

  /**
   * The alarm rang: a one-shot alarm turns off, a repeating one moves to its next day, and any
   * snooze ends.
   */
  public suspend fun onRang(id: Long) {
    val alarm = get(id) ?: return
    val next = alarm.copy(snoozedUntil = null, enabled = alarm.enabled && alarm.days.isNotEmpty())
    dao.upsert(AlarmEntity.from(next))
    schedule(next)
  }

  /** Rings the alarm again after [Snooze]. */
  public suspend fun snooze(id: Long) {
    val alarm = get(id) ?: return
    val snoozed = alarm.copy(snoozedUntil = clock.instant().plus(Snooze))
    dao.upsert(AlarmEntity.from(snoozed))
    schedule(snoozed)
  }

  @SuppressLint("MissingPermission")
  private fun schedule(alarm: Alarm) {
    val next = nextTrigger(alarm, ZonedDateTime.now(clock))
    if (next == null) {
      alarmManager.cancel(ringIntent(alarm.id))
      return
    }
    /*
     * setAlarmClock rings exactly, even in Doze, and shows as the system's next alarm. Lint looks
     * for SCHEDULE_EXACT_ALARM; this app holds USE_EXACT_ALARM, which grants the same.
     */
    alarmManager.setAlarmClock(
      AlarmManager.AlarmClockInfo(next.toInstant().toEpochMilli(), showIntent(alarm.id)),
      ringIntent(alarm.id),
    )
  }

  private fun ringIntent(id: Long): PendingIntent =
    PendingIntent.getBroadcast(
      context,
      id.toInt(),
      Intent(context, AlarmReceiver::class.java).putExtra(AlarmReceiver.EXTRA_ID, id),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

  /* What the system's "next alarm" chip opens: this alarm's editor. */
  private fun showIntent(id: Long): PendingIntent =
    PendingIntent.getActivity(
      context,
      id.toInt(),
      Intent(Intent.ACTION_VIEW, DeepLinks.alarmEditor(id).toUri()).setPackage(context.packageName),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
