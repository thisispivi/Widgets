package dev.pivi.widgets.feature.calendar

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * One month laid out in weeks.
 *
 * @property weekdays the column order, starting with the configured first day of the week.
 * @property weeks four to six rows of seven cells; `null` cells belong to the neighbouring months
 *   and stay empty, as on the mock-up.
 */
public data class MonthGrid(
  val month: YearMonth,
  val weekdays: List<DayOfWeek>,
  val weeks: List<List<CalendarDay?>>,
)

/** One day cell. */
public data class CalendarDay(val date: LocalDate, val isToday: Boolean, val hasEvents: Boolean)

private const val DAYS_IN_WEEK = 7

/** Lays out [month] starting weeks on [firstDayOfWeek]. Pure, so the edge cases are unit-tested. */
internal fun monthGrid(
  month: YearMonth,
  firstDayOfWeek: DayOfWeek,
  today: LocalDate,
  eventDays: Set<LocalDate>,
): MonthGrid {
  val weekdays = List(DAYS_IN_WEEK) { firstDayOfWeek.plus(it.toLong()) }
  val leading = Math.floorMod(month.atDay(1).dayOfWeek.value - firstDayOfWeek.value, DAYS_IN_WEEK)
  val cells: List<CalendarDay?> =
    List(leading) { null } +
      (1..month.lengthOfMonth()).map { day ->
        val date = month.atDay(day)
        CalendarDay(date, date == today, date in eventDays)
      }
  val padded = cells + List(Math.floorMod(-cells.size, DAYS_IN_WEEK)) { null }
  return MonthGrid(month, weekdays, padded.chunked(DAYS_IN_WEEK))
}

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
