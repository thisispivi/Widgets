package dev.pivi.widgets.feature.alarms

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * An alarm this app owns. Android gives no app access to another app's alarms, so the owner moved
 * from Samsung Clock to these.
 *
 * @property days repeat days; empty means a one-shot alarm, which turns itself off once it rings.
 * @property ringtone a ringtone URI; `null` is the system default alarm sound.
 * @property snoozedUntil when a snoozed alarm rings again; persisted so a reboot keeps the snooze.
 */
public data class Alarm(
  val id: Long = 0,
  val time: LocalTime = DefaultTime,
  val days: Set<DayOfWeek> = emptySet(),
  val label: String = "",
  val ringtone: String? = null,
  val vibrate: Boolean = true,
  val enabled: Boolean = true,
  val snoozedUntil: Instant? = null,
)

/** An alarm with its next ring time, as the widget lists it. */
public data class AlarmSlot(val alarm: Alarm, val next: ZonedDateTime?)

/** How long a snooze lasts. */
internal val Snooze: Duration = Duration.ofMinutes(10)

/** A new alarm starts at this time. */
private val DefaultTime: LocalTime = LocalTime.of(7, 0)

/** Alarms the widget shows. */
internal const val WIDGET_ALARMS = 3

private const val DAYS_AHEAD = 8

/**
 * When [alarm] rings next after [now], or `null` when it is off and not snoozed.
 *
 * `ZonedDateTime.of` resolves DST for us: a time inside the spring-forward gap rings at the first
 * valid instant after it, and a time in the autumn overlap rings at its first occurrence.
 */
internal fun nextTrigger(alarm: Alarm, now: ZonedDateTime): ZonedDateTime? {
  val snooze = alarm.snoozedUntil?.takeIf { it.isAfter(now.toInstant()) }?.atZone(now.zone)
  if (!alarm.enabled) return snooze
  val regular =
    (0 until DAYS_AHEAD)
      .asSequence()
      .map { ZonedDateTime.of(now.toLocalDate().plusDays(it.toLong()), alarm.time, now.zone) }
      .first { it.isAfter(now) && (alarm.days.isEmpty() || it.dayOfWeek in alarm.days) }
  return if (snooze != null && snooze.isBefore(regular)) snooze else regular
}

/**
 * The widget's alarms: the next [WIDGET_ALARMS] that will ring, soonest first; when fewer are on,
 * the rest are filled with the off ones by time of day, so the switches stay within reach.
 */
internal fun widgetSlots(alarms: List<Alarm>, now: ZonedDateTime): List<AlarmSlot> {
  val slots = alarms.map { AlarmSlot(it, nextTrigger(it, now)) }
  val ringing = slots.filter { it.next != null }.sortedBy { it.next }
  val off = slots.filter { it.next == null }.sortedBy { it.alarm.time }
  return (ringing + off).take(WIDGET_ALARMS)
}
