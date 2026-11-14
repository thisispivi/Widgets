package dev.pivi.widgets.feature.calendar

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * One month laid out in weeks.
 *
 * @property weekdays the column order, starting with the configured first day of the week.
 * @property weeks four to six full weeks; the days of the neighbouring months that complete them
 *   are there too, dimmed, as in Google Calendar's month view.
 * @property eventsLoaded `false` for the placeholder drawn right after a page turn, before the
 *   month's events are read; the section shows a loading bar meanwhile.
 * @property zone the zone of the clock the grid was built with, which a tapped day opens in.
 */
public data class MonthGrid(
  val month: YearMonth,
  val weekdays: List<DayOfWeek>,
  val weeks: List<List<CalendarDay>>,
  val zone: ZoneId,
  val eventsLoaded: Boolean = true,
)

/**
 * The coming week's busy days for the agenda.
 *
 * @property zone the zone of the clock the days were read with, which a tapped event opens in.
 */
public data class Agenda(val days: List<CalendarDay>, val zone: ZoneId)

/**
 * One day cell, with its events in start order.
 *
 * @property inMonth the day belongs to the month shown, not to a neighbouring one.
 */
public data class CalendarDay(
  val date: LocalDate,
  val isToday: Boolean,
  val events: List<CalendarEvent> = emptyList(),
  val inMonth: Boolean = true,
) {
  /** Whether anything is on this day. */
  val hasEvents: Boolean
    get() = events.isNotEmpty()
}

/**
 * An event as a day cell or the agenda shows it.
 *
 * @property color the calendar's or event's ARGB display color, as the calendar app shows it.
 * @property start the local start time on the day it begins; `null` for all-day events and for the
 *   following days of an event that spans several.
 */
public data class CalendarEvent(val title: String, val color: Int, val start: LocalTime? = null)

private const val DAYS_IN_WEEK = 7

/** The days [month]'s grid shows: whole weeks starting on [firstDayOfWeek]. */
internal fun gridDays(month: YearMonth, firstDayOfWeek: DayOfWeek): ClosedRange<LocalDate> {
  val first = month.atDay(1)
  val leading = Math.floorMod(first.dayOfWeek.value - firstDayOfWeek.value, DAYS_IN_WEEK)
  val cells = leading + month.lengthOfMonth()
  val weeks = (cells + DAYS_IN_WEEK - 1) / DAYS_IN_WEEK
  val start = first.minusDays(leading.toLong())
  return start..start.plusDays(weeks * DAYS_IN_WEEK - 1L)
}

/**
 * Lays out [month] starting weeks on [firstDayOfWeek]; `null` [events] are not read yet. Pure, so
 * the edge cases are unit-tested.
 */
internal fun monthGrid(
  month: YearMonth,
  firstDayOfWeek: DayOfWeek,
  today: LocalDate,
  events: Map<LocalDate, List<CalendarEvent>>?,
  zone: ZoneId,
): MonthGrid {
  val days = gridDays(month, firstDayOfWeek)
  val cells =
    generateSequence(days.start) { it.plusDays(1) }
      .takeWhile { it <= days.endInclusive }
      .map { CalendarDay(it, it == today, events?.get(it).orEmpty(), YearMonth.from(it) == month) }
      .toList()
  return MonthGrid(
    month,
    List(DAYS_IN_WEEK) { firstDayOfWeek.plus(it.toLong()) },
    cells.chunked(DAYS_IN_WEEK),
    zone = zone,
    eventsLoaded = events != null,
  )
}

/**
 * The days from [today] to [last] that have events, in order, for the agenda: days without events
 * are left out, so the list starts at the next busy day.
 */
internal fun agendaDays(
  today: LocalDate,
  last: LocalDate,
  events: Map<LocalDate, List<CalendarEvent>>,
): List<CalendarDay> =
  generateSequence(today) { it.plusDays(1) }
    .takeWhile { !it.isAfter(last) }
    .mapNotNull { date -> events[date]?.let { CalendarDay(date, date == today, it) } }
    .toList()

/**
 * The local dates an event instance covers. All-day events are stored as UTC midnights, so they are
 * read in UTC whatever the phone's zone; a timed event that ends exactly at midnight does not spill
 * into the next day.
 */
internal fun daysCovered(begin: Long, end: Long, allDay: Boolean, zone: ZoneId): List<LocalDate> {
  val readZone = if (allDay) ZoneOffset.UTC else zone
  val first = Instant.ofEpochMilli(begin).atZone(readZone).toLocalDate()
  val lastInstant = if (end > begin) end - 1 else begin
  val last = Instant.ofEpochMilli(lastInstant).atZone(readZone).toLocalDate()
  return generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.toList()
}
