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
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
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
  fun `the fixture maps to the current conditions`() = runTest {
    val report =
      client(ok = true)
        .forecast(0.0, 0.0)
        .toSnapshot(0.0, 0.0, clock.instant())
        .toReport("Cagliari", TemperatureUnit.Celsius, clock.instant())

    /* Cagliari at 09:50 with WMO 1, which Samsung Weather draws as cloud with sun. */
    assertEquals(WeatherCondition.PartlyCloudy, report.condition)
    assertEquals(35, report.rainChance)
    assertEquals(18.4, report.high)
    assertEquals(9.1, report.low)
    assertFalse(report.stale)
  }

  @Test
  fun `the WMO table matches Samsung Weather's icons`() {
    assertEquals(WeatherCondition.Clear, WeatherCondition.fromWmo(0))
    assertEquals(WeatherCondition.PartlyCloudy, WeatherCondition.fromWmo(1))
    assertEquals(WeatherCondition.PartlyCloudy, WeatherCondition.fromWmo(2))
    assertEquals(WeatherCondition.Cloudy, WeatherCondition.fromWmo(3))
    assertEquals(WeatherCondition.Rain, WeatherCondition.fromWmo(81))
    assertEquals(WeatherCondition.Thunderstorm, WeatherCondition.fromWmo(95))
  }

  @Test
  fun `a snapshot saved before the chance of rain existed still decodes`() = runTest {
    val snapshots = SnapshotStore(FakePreferencesDataStore())
    val old =
      """{"latitude":1.0,"longitude":2.0,"zone":"Europe/Rome","fetchedAt":0,""" +
        """"temperature":14.2,"weatherCode":1,"isDay":true,"high":null,"low":null}"""
    snapshots.save("weather", JsonObject.serializer(), Json.parseToJsonElement(old).jsonObject)
    val snapshot = snapshots.flow("weather", WeatherSnapshot.serializer()).first()
    assertEquals(null, snapshot?.rainChance)
    assertEquals(1, snapshot?.weatherCode)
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
  fun `moving without a network keeps the last place and its forecast`() = runTest {
    val settings = SettingsRepository(FakePreferencesDataStore())
    val snapshots = SnapshotStore(FakePreferencesDataStore())
    val oristano = WeatherLocation("Oristano", 39.90, 8.59)
    repository(settings, snapshots, ok = true) { cagliari }.follow(cagliari)

    val offline = repository(settings, snapshots, ok = false) { oristano }
    assertTrue(offline.refresh().isFailure)
    assertEquals(cagliari, settings.settings.first().location)
    assertTrue(offline.state.first() is SectionState.Ready)

    val online = repository(settings, snapshots, ok = true) { oristano }
    assertTrue(online.refresh().isSuccess)
    assertEquals(oristano, settings.settings.first().location)
    assertTrue(online.state.first() is SectionState.Ready)
  }

  @Test
  fun `a place keeps its name when the geocoder gives none`() {
    assertEquals(cagliari, namedPlace(null, 39.22, 9.12, cagliari, "Current location"))
    assertEquals("Quartu", namedPlace("Quartu", 39.22, 9.12, cagliari, "Current location").name)
    assertEquals(
      "Current location",
      namedPlace(null, 39.90, 8.59, cagliari, "Current location").name,
    )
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
        updatedAt = clock.instant(),
        stale = true,
        ageHours = 4,
        rainChance = 40,
      )
    header(SectionState.Loading) { onNode(hasContentDescriptionEqualTo("Loading…")).assertExists() }
    header(SectionState.NeedsSetup(Section.Weather)) {
      onNode(hasContentDescriptionEqualTo("Set up weather")).assertExists()
    }
    header(SectionState.Error("Couldn't reach Open-Meteo")) {
      onNode(hasText("Couldn't reach Open-Meteo")).assertExists()
    }
    header(SectionState.Ready(report)) {
      onNode(hasText("14°")).assertExists()
      onNode(hasText("updated 4 h ago")).assertExists()
      onNode(hasText("40%")).assertExists()
    }
    header(SectionState.Ready(report.copy(rainChance = null))) {
      onNode(hasText("%")).assertDoesNotExist()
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

  private fun repository(
    settings: SettingsRepository,
    snapshots: SnapshotStore,
    ok: Boolean,
    locate: suspend (WeatherLocation?) -> WeatherLocation? = { null },
  ) =
    WeatherRepository(
      ApplicationProvider.getApplicationContext(),
      settings,
      snapshots,
      client(ok),
      clock,
      locate,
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
