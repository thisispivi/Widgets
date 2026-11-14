package dev.pivi.widgets.feature.calendar

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.core.common.IoDispatcher
import dev.pivi.widgets.core.common.catchingCancellable
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.core.model.Settings
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.WeekFields
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * A calendar synced on the phone, for the picker.
 *
 * @property feed the owner account; for a subscribed feed such as Google's public holidays it names
 *   the feed, the same in every account that subscribes to it.
 */
public data class CalendarInfo(
  val id: Long,
  val name: String,
  val account: String,
  val color: Int,
  val visible: Boolean,
  val feed: String = "",
) {
  /** Google's public-holiday feeds, which the grid shows only on request and only once. */
  val isHoliday: Boolean
    get() = feed.endsWith(HOLIDAY_FEED)
}

private const val HOLIDAY_FEED = "#holiday@group.v.calendar.google.com"

/* A week ahead: what fits a 4x3 widget, and as far as anyone plans from the home screen. */
private const val AGENDA_DAYS = 7

/**
 * Days with events, from every account synced on the phone through `CalendarContract`, so there is
 * no Google sign-in. Months are read on demand; [invalidate] re-reads them after a calendar change
 * or at midnight.
 */
@Singleton
public class CalendarRepository
@Inject
internal constructor(
  @param:ApplicationContext private val context: Context,
  private val settings: SettingsRepository,
  private val clock: Clock,
  @param:IoDispatcher private val io: CoroutineDispatcher,
) {
  private val invalidations = MutableStateFlow(0)

  /* The last first-day setting read, so the placeholder can be built without suspending. */
  @Volatile private var firstDayOfWeek: DayOfWeek? = null

  /** Whether calendar access is granted; the accounts screen and the workers check it. */
  public fun hasPermission(): Boolean =
    context.checkSelfPermission(Manifest.permission.READ_CALENDAR) ==
      PackageManager.PERMISSION_GRANTED

  /** Re-reads every month being shown: events changed, or "today" moved. */
  public fun invalidate() {
    invalidations.update { it + 1 }
  }

  /** The month [offset] months from the current one. */
  public fun month(offset: Int): Flow<SectionState<MonthGrid>> =
    combine(settings.settings, invalidations) { settings, _ ->
      if (!hasPermission()) return@combine SectionState.NeedsSetup(Section.Calendar)
      catchingCancellable {
          firstDayOfWeek = settings.firstDayOfWeek
          val today = LocalDate.now(clock)
          val month = YearMonth.from(today).plusMonths(offset.toLong())
          val firstDay = settings.firstDayOfWeek ?: localeFirstDay()
          monthGrid(
            month,
            firstDay,
            today,
            events(gridDays(month, firstDay), shownCalendars(settings)),
            clock.zone,
          )
        }
        .fold(
          onSuccess = { SectionState.Ready(it) },
          onFailure = { SectionState.Error(context.getString(R.string.calendar_error)) },
        )
    }

  /**
   * The month [offset] months away without its events, built without I/O. The widget draws it the
   * moment the month changes, so a page turn never waits for the calendar provider.
   */
  public fun placeholder(offset: Int): SectionState<MonthGrid> {
    if (!hasPermission()) return SectionState.NeedsSetup(Section.Calendar)
    val today = LocalDate.now(clock)
    val month = YearMonth.from(today).plusMonths(offset.toLong())
    return SectionState.Ready(
      monthGrid(month, firstDayOfWeek ?: localeFirstDay(), today, events = null, clock.zone)
    )
  }

  private fun localeFirstDay(): DayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek

  /**
   * The days with events from today through the next [AGENDA_DAYS] days, for the agenda widget.
   * Each event carries its start time on the day it begins.
   */
  public fun agenda(): Flow<SectionState<Agenda>> =
    combine(settings.settings, invalidations) { settings, _ ->
      if (!hasPermission()) return@combine SectionState.NeedsSetup(Section.Calendar)
      catchingCancellable {
          val today = LocalDate.now(clock)
          val last = today.plusDays(AGENDA_DAYS - 1L)
          Agenda(agendaDays(today, last, events(today..last, shownCalendars(settings))), clock.zone)
        }
        .fold(
          onSuccess = { SectionState.Ready(it) },
          onFailure = { SectionState.Error(context.getString(R.string.calendar_error)) },
        )
    }

  /** Every calendar on the phone except public-holiday feeds, which have their own setting. */
  public suspend fun calendars(): List<CalendarInfo> = allCalendars().filterNot { it.isHoliday }

  /**
   * The calendars the grid reads: the chosen ones (every visible one by default) without holiday
   * feeds, plus at most one holiday feed. Each Google account subscribes to its own copy, so
   * several would repeat every holiday; the one in the phone's language wins.
   */
  private suspend fun shownCalendars(settings: Settings): Set<Long> {
    val all = allCalendars()
    val regular =
      all
        .filter { !it.isHoliday && (settings.calendarIds?.contains(it.id) ?: it.visible) }
        .map { it.id }
    if (!settings.showHolidays) return regular.toSet()
    val language = Locale.getDefault().language
    val holiday =
      all
        .filter { it.isHoliday && it.visible }
        .sortedWith(
          compareByDescending<CalendarInfo> { it.feed.startsWith("$language.") }.thenBy { it.id }
        )
        .firstOrNull()
    return (regular + listOfNotNull(holiday?.id)).toSet()
  }

  private suspend fun allCalendars(): List<CalendarInfo> =
    withContext(io) {
      if (!hasPermission()) return@withContext emptyList()
      context.contentResolver
        .query(
          CalendarContract.Calendars.CONTENT_URI,
          arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.CALENDAR_COLOR,
            CalendarContract.Calendars.VISIBLE,
            CalendarContract.Calendars.OWNER_ACCOUNT,
          ),
          null,
          null,
          CalendarContract.Calendars.ACCOUNT_NAME,
        )
        ?.use { cursor ->
          buildList {
            while (cursor.moveToNext()) {
              add(
                CalendarInfo(
                  id = cursor.getLong(cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)),
                  name =
                    cursor
                      .getString(
                        cursor.getColumnIndexOrThrow(
                          CalendarContract.Calendars.CALENDAR_DISPLAY_NAME
                        )
                      )
                      .orEmpty(),
                  account =
                    cursor
                      .getString(
                        cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_NAME)
                      )
                      .orEmpty(),
                  color =
                    cursor.getInt(
                      cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_COLOR)
                    ),
                  visible =
                    cursor.getInt(
                      cursor.getColumnIndexOrThrow(CalendarContract.Calendars.VISIBLE)
                    ) == 1,
                  feed =
                    cursor
                      .getString(
                        cursor.getColumnIndexOrThrow(CalendarContract.Calendars.OWNER_ACCOUNT)
                      )
                      .orEmpty(),
                )
              )
            }
          }
        }
        .orEmpty()
    }

  private suspend fun events(
    days: ClosedRange<LocalDate>,
    calendarIds: Set<Long>,
  ): Map<LocalDate, List<CalendarEvent>> =
    withContext(io) {
      val zone = clock.zone
      val begin = days.start.atStartOfDay(zone)
      val end = days.endInclusive.plusDays(1).atStartOfDay(zone)
      val uri =
        CalendarContract.Instances.CONTENT_URI.buildUpon()
          .also {
            ContentUris.appendId(it, begin.toInstant().toEpochMilli())
            ContentUris.appendId(it, end.toInstant().toEpochMilli())
          }
          .build()
      context.contentResolver
        .query(
          uri,
          arrayOf(
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.CALENDAR_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.DISPLAY_COLOR,
          ),
          null,
          null,
          /* All-day events first, then by start, as calendar apps list a day. */
          "${CalendarContract.Instances.ALL_DAY} DESC, ${CalendarContract.Instances.BEGIN} ASC",
        )
        ?.use { cursor ->
          val beginColumn = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
          val endColumn = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
          val allDayColumn = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
          val calendarColumn = cursor.getColumnIndexOrThrow(CalendarContract.Instances.CALENDAR_ID)
          val titleColumn = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
          val colorColumn = cursor.getColumnIndexOrThrow(CalendarContract.Instances.DISPLAY_COLOR)
          val byDay = mutableMapOf<LocalDate, MutableList<CalendarEvent>>()
          while (cursor.moveToNext()) {
            if (cursor.getLong(calendarColumn) !in calendarIds) continue
            val begin = cursor.getLong(beginColumn)
            val allDay = cursor.getInt(allDayColumn) == 1
            val event =
              CalendarEvent(
                cursor.getString(titleColumn).orEmpty().ifBlank { untitled },
                cursor.getInt(colorColumn),
              )
            /* The start time belongs to the first day only; later days of the event are all-day. */
            val start = if (allDay) null else Instant.ofEpochMilli(begin).atZone(zone).toLocalTime()
            daysCovered(begin, cursor.getLong(endColumn), allDay, zone).forEachIndexed { index, day
              ->
              if (day in days) {
                byDay
                  .getOrPut(day) { mutableListOf() }
                  .add(if (index == 0) event.copy(start = start) else event)
              }
            }
          }
          byDay
        }
        .orEmpty()
    }

  private val untitled: String
    get() = context.getString(R.string.calendar_untitled)
}
