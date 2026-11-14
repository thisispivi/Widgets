package dev.pivi.widgets.widgets

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.glance.appwidget.testing.unit.GlanceAppWidgetUnitTest
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescriptionEqualTo
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import dev.pivi.widgets.core.designsystem.WidgetStyle
import dev.pivi.widgets.core.designsystem.WidgetStyleTheme
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.core.model.TemperatureUnit
import dev.pivi.widgets.feature.health.HealthSummary
import dev.pivi.widgets.feature.smarthome.LightState
import dev.pivi.widgets.feature.weather.WeatherCondition
import dev.pivi.widgets.feature.weather.WeatherReport
import dev.pivi.widgets.widgets.clock.ClockContent
import dev.pivi.widgets.widgets.clock.ClockWidget
import dev.pivi.widgets.widgets.health.HealthContent
import dev.pivi.widgets.widgets.health.HealthWidget
import dev.pivi.widgets.widgets.light.LightContent
import dev.pivi.widgets.widgets.light.LightWidget
import dev.pivi.widgets.widgets.weather.WeatherContent
import dev.pivi.widgets.widgets.weather.WeatherWidget
import java.time.Instant
import kotlin.time.Duration.Companion.seconds
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/* A plain Application: the real one schedules work and publishes previews on start. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class WidgetSetTest {
  private val report =
    WeatherReport(
      place = "Cagliari",
      unit = TemperatureUnit.Celsius,
      condition = WeatherCondition.PartlyCloudy,
      isDay = true,
      temperature = 14.2,
      high = 18.0,
      low = 9.0,
      updatedAt = Instant.EPOCH,
      stale = false,
      ageHours = 0,
      rainChance = 35,
    )

  @Test
  fun `the 2x2 weather shows the place and the chance, the wide one the range`() {
    render(WeatherWidget.Compact, { WeatherContent(SectionState.Ready(report)) }) {
      onNode(hasText("Cagliari · 35%")).assertExists()
      onNode(hasText("H 18° L 9°")).assertDoesNotExist()
    }
    render(WeatherWidget.Wide, { WeatherContent(SectionState.Ready(report)) }) {
      onNode(hasText("H 18° L 9°")).assertExists()
    }
  }

  @Test
  fun `the clock widget has the clock and the weather`() {
    render(ClockWidget.Wide, { ClockContent(SectionState.Ready(report)) }) {
      onNode(hasContentDescriptionEqualTo("Open the clock")).assertExists()
      onNode(hasText("14°")).assertExists()
    }
  }

  @Test
  fun `the activity and light widgets draw their section`() {
    render(
      HealthWidget.Strip,
      { HealthContent(SectionState.Ready(HealthSummary("", 6241, 38, 312))) },
    ) {
      onNode(hasText("38 min")).assertExists()
    }
    render(
      LightWidget.Cell,
      { LightContent(SectionState.Ready(LightState("1", "Lamp", isOn = true, available = true))) },
    ) {
      onNode(hasContentDescriptionEqualTo("Turn Lamp off")).assertExists()
    }
  }

  private fun render(
    size: DpSize,
    content: @Composable () -> Unit,
    assertions: GlanceAppWidgetUnitTest.() -> Unit,
  ) =
    runGlanceAppWidgetUnitTest(timeout = 10.seconds) {
      setContext(ApplicationProvider.getApplicationContext())
      setAppWidgetSize(size)
      provideComposable { WidgetStyleTheme(WidgetStyle()) { content() } }
      assertions()
    }
}
