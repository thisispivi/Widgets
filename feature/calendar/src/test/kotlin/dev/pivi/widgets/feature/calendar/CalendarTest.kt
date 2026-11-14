package dev.pivi.widgets.feature.calendar

import android.Manifest
import android.app.Application
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescriptionEqualTo
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.core.testing.FakePreferencesDataStore
import dev.pivi.widgets.core.testing.fixedClock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class CalendarTest {
  private val today = LocalDate.of(2026, 11, 13)
  private val rome = ZoneId.of("Europe/Rome")

  @Test
  fun `a Monday-first November 2026 needs six rows`() {
    val grid = monthGrid(YearMonth.of(2026, 11), DayOfWeek.MONDAY, today, emptyMap(), rome)
    assertEquals(DayOfWeek.MONDAY, grid.weekdays.first())
    assertEquals(6, grid.weeks.size)
    /* October's last days fill the first week, dimmed. */
    assertEquals(LocalDate.of(2026, 10, 26), grid.weeks[0][0].date)
    assertFalse(grid.weeks[0][0].inMonth)
    assertEquals(LocalDate.of(2026, 11, 1), grid.weeks[0][6].date)
    assertTrue(grid.weeks[0][6].inMonth)
    assertEquals(LocalDate.of(2026, 12, 6), grid.weeks.last().last().date)
    assertTrue(grid.weeks.all { it.size == 7 })
  }

  @Test
  fun `a Sunday-first locale starts November 2026 in the first cell`() {
    val grid = monthGrid(YearMonth.of(2026, 11), DayOfWeek.SUNDAY, today, emptyMap(), rome)
    assertEquals(DayOfWeek.SUNDAY, grid.weekdays.first())
    assertEquals(LocalDate.of(2026, 11, 1), grid.weeks[0][0].date)
    assertEquals(5, grid.weeks.size)
  }

  @Test
  fun `28 to 31 day months and leap years lay out fully`() {
    assertEquals(
      4,
      monthGrid(YearMonth.of(2026, 2), DayOfWeek.SUNDAY, today, emptyMap(), rome).weeks.size,
    )
    val leap = monthGrid(YearMonth.of(2028, 2), DayOfWeek.MONDAY, today, emptyMap(), rome)
    assertEquals(29, leap.weeks.flatten().count { it.inMonth })
    val january = monthGrid(YearMonth.of(2027, 1), DayOfWeek.MONDAY, today, emptyMap(), rome)
    assertEquals(31, january.weeks.flatten().count { it.inMonth })
  }

  @Test
  fun `today and event days are marked`() {
    val grid =
      monthGrid(
        YearMonth.of(2026, 11),
        DayOfWeek.MONDAY,
        today,
        mapOf(LocalDate.of(2026, 11, 3) to listOf(CalendarEvent("Dentist", 0))),
        rome,
      )
    val days = grid.weeks.flatten()
    assertTrue(days.single { it.isToday }.date == today)
    assertTrue(days.single { it.hasEvents }.date == LocalDate.of(2026, 11, 3))
  }

  @Test
  fun `all-day events are read in UTC whatever the phone's zone`() {
    val begin = Instant.parse("2026-11-13T00:00:00Z").toEpochMilli()
    val end = Instant.parse("2026-11-14T00:00:00Z").toEpochMilli()
    assertEquals(
      listOf(LocalDate.of(2026, 11, 13)),
      daysCovered(begin, end, allDay = true, ZoneId.of("America/Los_Angeles")),
    )
  }

  @Test
  fun `timed events cover every local day they touch but not the midnight they end on`() {
    val rome = ZoneId.of("Europe/Rome")
    val overnight =
      daysCovered(
        Instant.parse("2026-11-13T22:00:00Z").toEpochMilli(),
        Instant.parse("2026-11-14T01:00:00Z").toEpochMilli(),
        allDay = false,
        rome,
      )
    assertEquals(listOf(LocalDate.of(2026, 11, 13), LocalDate.of(2026, 11, 14)), overnight)
    val toMidnight =
      daysCovered(
        Instant.parse("2026-11-13T22:00:00Z").toEpochMilli(),
        Instant.parse("2026-11-13T23:00:00Z").toEpochMilli(),
        allDay = false,
        rome,
      )
    assertEquals(listOf(LocalDate.of(2026, 11, 13)), toMidnight)
  }

  @Test
  fun `a DST change inside an event does not lose a day`() {
    val rome = ZoneId.of("Europe/Rome")
    val days =
      daysCovered(
        Instant.parse("2026-10-24T20:00:00Z").toEpochMilli(),
        Instant.parse("2026-10-25T10:00:00Z").toEpochMilli(),
        allDay = false,
        rome,
      )
    assertEquals(listOf(LocalDate.of(2026, 10, 24), LocalDate.of(2026, 10, 25)), days)
  }

  @Test
  fun `the offset pages across year boundaries and needs the permission`() = runTest {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val repository =
      CalendarRepository(
        app,
        SettingsRepository(FakePreferencesDataStore()),
        fixedClock("2026-12-20T10:00"),
        Dispatchers.Unconfined,
      )
    assertEquals(SectionState.NeedsSetup(Section.Calendar), repository.month(0).first())

    shadowOf(app).grantPermissions(Manifest.permission.READ_CALENDAR)
    val next = repository.month(1).first() as SectionState.Ready
    assertEquals(YearMonth.of(2027, 1), next.value.month)
    val back = repository.month(-12).first() as SectionState.Ready
    assertEquals(YearMonth.of(2025, 12), back.value.month)
    assertNull(next.value.weeks.flatten().firstOrNull { it.isToday })
    assertTrue(next.value.eventsLoaded)
  }

  @Test
  fun `the placeholder draws the new month at once, without events`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val repository =
      CalendarRepository(
        app,
        SettingsRepository(FakePreferencesDataStore()),
        fixedClock("2026-12-20T10:00"),
        Dispatchers.Unconfined,
      )
    assertEquals(SectionState.NeedsSetup(Section.Calendar), repository.placeholder(1))

    shadowOf(app).grantPermissions(Manifest.permission.READ_CALENDAR)
    val grid = (repository.placeholder(1) as SectionState.Ready).value
    assertEquals(YearMonth.of(2027, 1), grid.month)
    assertFalse(grid.eventsLoaded)
    assertTrue(grid.weeks.flatten().none { it.hasEvents })
  }

  @Test
  fun `every tap pages from the stored offset, and the title goes back to this month`() {
    assertEquals(1, nextOffset(0, 1))
    assertEquals(-2, nextOffset(-1, -1))
    assertEquals(0, nextOffset(5, 0))
    /* Ten fast taps, each reading the previous one's write, end ten months on. */
    val afterTen = (1..10).fold(0) { offset, _ -> nextOffset(offset, 1) }
    assertEquals(10, afterTen)
  }

  @Test
  fun `the section renders all four states`() {
    val grid = monthGrid(YearMonth.of(2026, 11), DayOfWeek.MONDAY, today, emptyMap(), rome)
    render(SectionState.Loading) { onNode(hasContentDescriptionEqualTo("Loading…")).assertExists() }
    render(SectionState.NeedsSetup(Section.Calendar)) {
      onNode(hasContentDescriptionEqualTo("Allow calendar access")).assertExists()
    }
    render(SectionState.Error("Couldn't read the calendar")) {
      onNode(hasText("Couldn't read the calendar")).assertExists()
    }
    render(SectionState.Ready(grid)) {
      onNode(hasContentDescriptionEqualTo("Next month")).assertExists()
      onNode(hasText("13")).assertExists()
      onNode(hasContentDescriptionEqualTo("Loading events…")).assertDoesNotExist()
    }
    render(SectionState.Ready(grid.copy(eventsLoaded = false))) {
      onNode(hasContentDescriptionEqualTo("Loading events…")).assertExists()
      onNode(hasText("13")).assertExists()
    }
  }

  private fun render(
    state: SectionState<MonthGrid>,
    assertions: androidx.glance.appwidget.testing.unit.GlanceAppWidgetUnitTest.() -> Unit,
  ) =
    runGlanceAppWidgetUnitTest(timeout = 10.seconds) {
      setContext(ApplicationProvider.getApplicationContext())
      provideComposable { CalendarSection(state) }
      assertions()
    }
}
