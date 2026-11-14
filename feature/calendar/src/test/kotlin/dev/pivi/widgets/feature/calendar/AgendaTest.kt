package dev.pivi.widgets.feature.calendar

import androidx.glance.appwidget.testing.unit.GlanceAppWidgetUnitTest
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescription
import androidx.glance.testing.unit.hasContentDescriptionEqualTo
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en")
class AgendaTest {
  private val today = LocalDate.of(2026, 11, 13)
  private val rome = ZoneId.of("Europe/Rome")
  private val standup = CalendarEvent("Standup", 0, LocalTime.of(9, 30))
  private val trip = CalendarEvent("Trip", 0)

  @Test
  fun `the agenda skips days without events and starts at today`() {
    val days =
      agendaDays(
        today,
        today.plusDays(6),
        mapOf(today.plusDays(2) to listOf(standup), today to listOf(trip)),
      )
    assertEquals(listOf(today, today.plusDays(2)), days.map { it.date })
    assertTrue(days.first().isToday)
  }

  @Test
  fun `each day is a heading followed by its events`() {
    val lines = agendaLines(listOf(CalendarDay(today, true, listOf(trip, standup))))
    assertEquals(3, lines.size)
    assertTrue(lines[0] is AgendaLine.Day)
    assertEquals(standup, (lines[2] as AgendaLine.Event).event)
  }

  @Test
  fun `the section renders all four states, times and all-day events`() {
    render(SectionState.Loading) { onNode(hasContentDescriptionEqualTo("Loading…")).assertExists() }
    render(SectionState.NeedsSetup(Section.Calendar)) {
      onNode(hasContentDescriptionEqualTo("Allow calendar access")).assertExists()
    }
    render(SectionState.Error("Couldn't read the calendar")) {
      onNode(hasText("Couldn't read the calendar")).assertExists()
    }
    render(SectionState.Ready(Agenda(emptyList(), rome))) {
      onNode(hasText("Nothing in the next 7 days")).assertExists()
    }
    render(
      SectionState.Ready(Agenda(listOf(CalendarDay(today, true, listOf(trip, standup))), rome))
    ) {
      onNode(hasText("Today")).assertExists()
      onNode(hasText("All day")).assertExists()
      /* The JDK puts a narrow no-break space before AM, so only the parts around it are matched. */
      onNode(hasText("9:30")).assertExists()
      onNode(hasContentDescription(", Standup")).assertExists()
    }
  }

  @Test
  fun `more lines than a column holds end with how many are hidden`() {
    val busy = CalendarDay(today, true, List(12) { CalendarEvent("Event $it", 0) })
    render(SectionState.Ready(Agenda(listOf(busy), rome))) {
      onNode(hasText("+5 more")).assertExists()
    }
  }

  private fun render(
    state: SectionState<Agenda>,
    assertions: GlanceAppWidgetUnitTest.() -> Unit,
  ) =
    runGlanceAppWidgetUnitTest(timeout = 10.seconds) {
      setContext(ApplicationProvider.getApplicationContext())
      provideComposable { AgendaSection(state) }
      assertions()
    }
}
