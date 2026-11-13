package dev.pivi.widgets.feature.alarms

import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescriptionEqualTo
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AlarmTest {
  private val rome = ZoneId.of("Europe/Rome")

  private fun at(text: String) = LocalDateTime.parse(text).atZone(rome)

  @Test
  fun `a one-shot alarm later today rings today, an earlier one tomorrow`() {
    val now = at("2026-11-13T08:52")
    assertEquals(at("2026-11-13T09:00"), nextTrigger(Alarm(time = LocalTime.of(9, 0)), now))
    assertEquals(at("2026-11-14T07:00"), nextTrigger(Alarm(time = LocalTime.of(7, 0)), now))
  }

  @Test
  fun `the alarm time itself counts as past`() {
    val now = at("2026-11-13T07:00")
    assertEquals(at("2026-11-14T07:00"), nextTrigger(Alarm(time = LocalTime.of(7, 0)), now))
  }

  @Test
  fun `repeat days skip to the next listed day, across the week boundary`() {
    val friday = at("2026-11-13T08:00")
    val weekdays =
      Alarm(time = LocalTime.of(7, 0), days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY))
    assertEquals(at("2026-11-16T07:00"), nextTrigger(weekdays, friday))
    val fridays = Alarm(time = LocalTime.of(7, 0), days = setOf(DayOfWeek.FRIDAY))
    assertEquals(at("2026-11-20T07:00"), nextTrigger(fridays, friday))
  }

  @Test
  fun `a time inside the spring-forward gap rings at the first valid instant`() {
    /* Europe/Rome jumps from 02:00 to 03:00 on 29 March 2026. */
    val now = at("2026-03-28T23:00")
    val next = nextTrigger(Alarm(time = LocalTime.of(2, 30)), now)
    assertEquals(ZonedDateTime.of(2026, 3, 29, 3, 30, 0, 0, rome), next)
  }

  @Test
  fun `a time in the autumn overlap rings once, at its first occurrence`() {
    /* 02:30 happens twice on 25 October 2026; the first is still summer time (+02:00). */
    val now = at("2026-10-24T23:00")
    val next = nextTrigger(Alarm(time = LocalTime.of(2, 30)), now)
    assertEquals(Instant.parse("2026-10-25T00:30:00Z"), next?.toInstant())
  }

  @Test
  fun `a disabled alarm only rings for a pending snooze`() {
    val now = at("2026-11-13T07:05")
    assertNull(nextTrigger(Alarm(enabled = false), now))
    val snoozed = Alarm(enabled = false, snoozedUntil = now.plusMinutes(10).toInstant())
    assertEquals(now.plusMinutes(10), nextTrigger(snoozed, now))
  }

  @Test
  fun `the widget lists the next three on, then fills with off ones`() {
    val now = at("2026-11-13T08:00")
    val alarms =
      listOf(
        Alarm(id = 1, time = LocalTime.of(7, 0)),
        Alarm(id = 2, time = LocalTime.of(9, 0)),
        Alarm(id = 3, time = LocalTime.of(6, 0), enabled = false),
        Alarm(id = 4, time = LocalTime.of(5, 0), enabled = false),
      )
    assertEquals(listOf(2L, 1L, 4L), widgetSlots(alarms, now).map { it.alarm.id })
  }

  @Test
  fun `days survive the database bitmask`() {
    val alarm =
      Alarm(id = 5, time = LocalTime.of(6, 45), days = setOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY))
    assertEquals(alarm, AlarmEntity.from(alarm).toAlarm())
  }

  @Test
  fun `the section renders all four states`() {
    render(SectionState.Loading) { onNode(hasText("Loading…")).assertExists() }
    render(SectionState.NeedsSetup(Section.Alarms)) {
      onNode(hasContentDescriptionEqualTo("Set up alarms")).assertExists()
    }
    render(SectionState.Error("Broken")) { onNode(hasText("Broken")).assertExists() }
    render(SectionState.Ready(listOf(AlarmSlot(Alarm(id = 1, time = LocalTime.of(7, 0)), null)))) {
      val time = LocalTime.of(7, 0).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
      onNode(hasContentDescriptionEqualTo("Turn off the $time alarm")).assertExists()
    }
  }

  private fun render(
    state: SectionState<List<AlarmSlot>>,
    assertions: androidx.glance.appwidget.testing.unit.GlanceAppWidgetUnitTest.() -> Unit,
  ) =
    runGlanceAppWidgetUnitTest(timeout = 10.seconds) {
      setContext(ApplicationProvider.getApplicationContext())
      provideComposable { AlarmsSection(state) }
      assertions()
    }
}
