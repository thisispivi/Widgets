package dev.pivi.widgets.feature.health

import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescriptionEqualTo
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import java.time.Duration
import java.time.LocalDate
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HealthTest {
  private val today = LocalDate.of(2026, 11, 13)

  @Test
  fun `active calories are used when there are any`() {
    val summary =
      summarize(today, 6241, activeKcal = 312.4, totalKcal = 1900.0, Duration.ofMinutes(38))
    assertEquals(HealthSummary("2026-11-13", 6241, 38, 312, caloriesAreTotal = false), summary)
  }

  @Test
  fun `without active calories the total stands in and says so`() {
    val missing = summarize(today, 10, activeKcal = null, totalKcal = 1900.0, null)
    assertEquals(HealthSummary("2026-11-13", 10, 0, 1900, caloriesAreTotal = true), missing)
    val zero = summarize(today, 10, activeKcal = 0.0, totalKcal = 1900.0, null)
    assertEquals(true, zero.caloriesAreTotal)
  }

  @Test
  fun `no data at all is zeros, not total`() {
    assertEquals(
      HealthSummary("2026-11-13", 0, 0, 0, false),
      summarize(today, null, null, null, null),
    )
  }

  @Test
  fun `the section renders all four states`() {
    render(SectionState.Loading) { onNode(hasContentDescriptionEqualTo("Loading…")).assertExists() }
    render(SectionState.NeedsSetup(Section.Health)) {
      onNode(hasContentDescriptionEqualTo("Connect Health Connect")).assertExists()
    }
    render(SectionState.Error("Couldn't read Health Connect")) {
      onNode(hasText("Couldn't read Health Connect")).assertExists()
    }
    render(
      SectionState.Ready(HealthSummary("2026-11-13", 6241, 38, 1900, caloriesAreTotal = true))
    ) {
      onNode(hasText("1,900 kcal total")).assertExists()
      onNode(hasText("38 min")).assertExists()
    }
  }

  private fun render(
    state: SectionState<HealthSummary>,
    assertions: androidx.glance.appwidget.testing.unit.GlanceAppWidgetUnitTest.() -> Unit,
  ) =
    runGlanceAppWidgetUnitTest(timeout = 10.seconds) {
      setContext(ApplicationProvider.getApplicationContext())
      provideComposable { HealthSection(state) }
      assertions()
    }
}
