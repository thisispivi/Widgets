package dev.pivi.widgets.feature.weather

import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescriptionEqualTo
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.datastore.SnapshotStore
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.core.model.TemperatureUnit
import dev.pivi.widgets.core.model.WeatherLocation
import dev.pivi.widgets.core.testing.FakePreferencesDataStore
import dev.pivi.widgets.core.testing.fixedClock
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.time.Instant
import java.time.LocalTime
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WeatherTest {
  private val fixture = javaClass.getResource("/forecast.json")!!.readText()
  private val cagliari = WeatherLocation("Cagliari", 39.22, 9.12)

  /* 09:50 in Rome on the fixture's first day. */
  private val clock = fixedClock("2026-11-13T09:50")

  @Test
  fun `the fixture maps to the windowed report`() = runTest {
    val report =
      client(ok = true)
        .forecast(0.0, 0.0)
        .toSnapshot(0.0, 0.0, clock.instant())
        .toReport("Cagliari", TemperatureUnit.Celsius, clock.instant())

    assertEquals(WeatherCondition.Clear, report.condition)
    assertEquals(18.4, report.high)
    assertEquals(9.1, report.low)
    assertEquals(HOURLY_SLOTS, report.hours.size)
    assertEquals(HourSlot(LocalTime.of(9, 0), 12.5, WeatherCondition.Clear), report.hours.first())
    assertEquals(WeatherCondition.Cloudy, report.hours[2].condition)
    assertEquals(DayPart(WeatherCondition.PartlyCloudy, 23.0, 25.5), report.morning)
    assertEquals(DayPart(WeatherCondition.Rain, 26.0, 28.5), report.afternoon)
    assertFalse(report.stale)
  }

  @Test
  fun `a tie goes to the more severe condition`() {
    val conditions =
      listOf(
        WeatherCondition.Clear,
        WeatherCondition.Rain,
        WeatherCondition.Rain,
        WeatherCondition.Clear,
      )
    assertEquals(WeatherCondition.Rain, dominant(conditions))
  }

  @Test
  fun `a snapshot older than three hours is stale and says how old`() = runTest {
    val fetched = Instant.parse("2026-11-13T04:00:00Z")
    val report =
      client(ok = true)
        .forecast(0.0, 0.0)
        .toSnapshot(0.0, 0.0, fetched)
        .toReport("Cagliari", TemperatureUnit.Celsius, clock.instant())
    assertTrue(report.stale)
    assertEquals(4, report.ageHours)
  }

  @Test
  fun `the repository walks through every state`() = runTest {
    val settings = SettingsRepository(FakePreferencesDataStore())
    val snapshots = SnapshotStore(FakePreferencesDataStore())
    val failing = repository(settings, snapshots, ok = false)
    assertEquals(SectionState.NeedsSetup(Section.Weather), failing.state.first())

    settings.setLocation(cagliari)
    assertEquals(SectionState.Loading, failing.state.first())
    assertTrue(failing.refresh().isFailure)
    assertEquals(SectionState.Error("Couldn't reach Open-Meteo"), failing.state.first())

    val working = repository(settings, snapshots, ok = true)
    assertTrue(working.refresh().isSuccess)
    assertTrue(working.state.first() is SectionState.Ready)

    /* No network later: the last forecast stays. */
    assertTrue(failing.refresh().isFailure)
    assertTrue(failing.state.first() is SectionState.Ready)
  }

  @Test
  fun `the header renders all four states`() {
    val report =
      WeatherReport(
        place = "Cagliari",
        unit = TemperatureUnit.Celsius,
        condition = WeatherCondition.Clear,
        isDay = true,
        temperature = 14.2,
        high = 18.0,
        low = 9.0,
        hours = emptyList(),
        morning = null,
        afternoon = null,
        updatedAt = clock.instant(),
        stale = true,
        ageHours = 4,
      )
    header(SectionState.Loading) { onNode(hasText("Loading…")).assertExists() }
    header(SectionState.NeedsSetup(Section.Weather)) {
      onNode(hasContentDescriptionEqualTo("Set up weather")).assertExists()
    }
    header(SectionState.Error("Couldn't reach Open-Meteo")) {
      onNode(hasText("Couldn't reach Open-Meteo")).assertExists()
    }
    header(SectionState.Ready(report)) {
      onNode(hasText("☀ 14°")).assertExists()
      onNode(hasText("updated 4 h ago")).assertExists()
    }
  }

  private fun header(
    state: SectionState<WeatherReport>,
    assertions: androidx.glance.appwidget.testing.unit.GlanceAppWidgetUnitTest.() -> Unit,
  ) =
    runGlanceAppWidgetUnitTest(timeout = 10.seconds) {
      setContext(ApplicationProvider.getApplicationContext())
      provideComposable { WeatherHeader(state) }
      assertions()
    }

  private fun repository(settings: SettingsRepository, snapshots: SnapshotStore, ok: Boolean) =
    WeatherRepository(
      ApplicationProvider.getApplicationContext(),
      settings,
      snapshots,
      client(ok),
      clock,
    )

  private fun client(ok: Boolean) =
    OpenMeteoClient(
      HttpClient(
        MockEngine {
          if (ok)
            respond(
              fixture,
              HttpStatusCode.OK,
              headersOf(HttpHeaders.ContentType, "application/json"),
            )
          else respondError(HttpStatusCode.ServiceUnavailable)
        }
      ) {
        openMeteoDefaults()
      }
    )
}
