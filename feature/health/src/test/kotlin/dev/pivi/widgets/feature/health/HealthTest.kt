package dev.pivi.widgets.feature.health

import android.app.Activity
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescriptionEqualTo
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.datastore.SnapshotStore
import dev.pivi.widgets.core.model.HealthProvider
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.core.testing.FakePreferencesDataStore
import dev.pivi.widgets.core.testing.fixedClock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HealthTest {
  private val today = LocalDate.of(2026, 11, 13)

  @Test
  fun `today's totals become the summary`() {
    val summary = summarize(today, HealthTotals(6241, Duration.ofMinutes(38), activeKcal = 312.4f))
    assertEquals(HealthSummary("2026-11-13", 6241, 38, 312), summary)
  }

  @Test
  fun `a metric with no data today is zero`() {
    assertEquals(
      HealthSummary("2026-11-13", 0, 0, 0),
      summarize(today, HealthTotals(null, null, null)),
    )
  }

  @Test
  fun `automatic uses Samsung Health when it is there, Health Connect otherwise`() = runTest {
    val samsung = FakeSource(HealthAccess.NotGranted)
    val healthConnect = FakeSource(HealthAccess.Granted)
    val repository = repository(samsung, healthConnect)
    assertEquals(HealthProvider.SamsungHealth, repository.provider())

    samsung.access = HealthAccess.Unavailable
    assertEquals(HealthProvider.HealthConnect, repository.provider())
    samsung.access = HealthAccess.SdkMissing
    assertEquals(HealthProvider.HealthConnect, repository.provider())
    assertEquals(HealthAccess.Granted, repository.access())
  }

  @Test
  fun `a chosen source wins over the automatic pick`() = runTest {
    val settings = SettingsRepository(FakePreferencesDataStore())
    val repository =
      repository(FakeSource(HealthAccess.Granted), FakeSource(HealthAccess.NotGranted), settings)
    settings.setHealthProvider(HealthProvider.HealthConnect)
    assertEquals(HealthProvider.HealthConnect, repository.provider())
    assertEquals(HealthAccess.NotGranted, repository.access())
  }

  @Test
  fun `Health Connect totals are marked, so a tap opens the right app`() = runTest {
    val healthConnect = FakeSource(HealthAccess.Granted)
    val repository = repository(FakeSource(HealthAccess.Unavailable), healthConnect)
    assertTrue(repository.refresh().isSuccess)
    val summary = (repository.state.first() as SectionState.Ready).value
    assertEquals(HealthSummary("2026-11-13", 6241, 38, 312, healthConnect = true), summary)
  }

  @Test
  fun `a source that cannot say where access stands is a failed read, not a crash`() = runTest {
    val healthConnect = FakeSource(HealthAccess.Granted)
    val repository = repository(FakeSource(HealthAccess.Unavailable), healthConnect)
    healthConnect.broken = true
    assertTrue(repository.refresh().isFailure)
    assertEquals(SectionState.Error("Couldn't read health data"), repository.state.first())
  }

  @Test
  fun `the section renders all four states`() {
    render(SectionState.Loading) { onNode(hasContentDescriptionEqualTo("Loading…")).assertExists() }
    render(SectionState.NeedsSetup(Section.Health)) {
      onNode(hasContentDescriptionEqualTo("Connect a health app")).assertExists()
    }
    render(SectionState.Error("Couldn't read health data")) {
      onNode(hasText("Couldn't read health data")).assertExists()
    }
    render(SectionState.Ready(HealthSummary("2026-11-13", 6241, 38, 1900))) {
      onNode(hasText("1,900 kcal")).assertExists()
      onNode(hasText("38 min")).assertExists()
    }
  }

  private class FakeSource(var access: HealthAccess) : HealthSource {
    var broken = false

    override suspend fun access(): HealthAccess {
      check(!broken) { "The health service is not answering" }
      return access
    }

    override suspend fun requestAccess(activity: Activity) = Unit

    override suspend fun disconnect(activity: Activity) {
      access = HealthAccess.NotGranted
    }

    override suspend fun totals(from: LocalDateTime, to: LocalDateTime): HealthTotals =
      HealthTotals(6241, Duration.ofMinutes(38), activeKcal = 312.4f)
  }

  private fun repository(
    samsung: HealthSource,
    healthConnect: HealthSource,
    settings: SettingsRepository = SettingsRepository(FakePreferencesDataStore()),
  ) =
    HealthRepository(
      ApplicationProvider.getApplicationContext(),
      settings,
      SnapshotStore(FakePreferencesDataStore()),
      fixedClock("2026-11-13T09:50"),
      samsung,
      healthConnect,
    )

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
