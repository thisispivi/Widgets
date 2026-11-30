package dev.pivi.widgets.feature.smarthome

import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescriptionEqualTo
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.datastore.SnapshotStore
import dev.pivi.widgets.core.model.LightDevice
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.core.testing.FakePreferencesDataStore
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A home with one lamp; [delayMs] makes the bridge slow, [refuse] makes it fail. */
private class FakeLightControl(
  var access: BridgeAccess = BridgeAccess.Paired,
  var on: Boolean = false,
  var delayMs: Long = 0,
  var refuse: Boolean = false,
) : LightControl {
  override suspend fun access(): BridgeAccess = access

  override suspend fun pair(): Boolean = true

  override suspend fun devices(): List<LightDevice> = listOf(Lamp)

  override suspend fun isOn(id: String): Boolean? = on

  override suspend fun setOn(id: String, on: Boolean) {
    delay(delayMs)
    check(!refuse) { "refused" }
    this.on = on
  }
}

private val Lamp = LightDevice("hue-1", "Lamp")

@RunWith(RobolectricTestRunner::class)
class LightTest {
  private val settings = SettingsRepository(FakePreferencesDataStore())
  private val snapshots = SnapshotStore(FakePreferencesDataStore())

  @Test
  fun `no device or no access needs setup`() = runTest {
    val control = FakeLightControl()
    val repository = LightRepository(control, settings, snapshots)
    assertEquals(SectionState.NeedsSetup(Section.Light), repository.state.first())
    settings.setLight(Lamp)
    control.access = BridgeAccess.NotPaired
    assertEquals(SectionState.NeedsSetup(Section.Light), repository.state.first())
  }

  @Test
  fun `a toggle shows the new state before the light answers, then confirms it`() = runTest {
    val control = FakeLightControl(delayMs = 1_000)
    val repository = LightRepository(control, settings, snapshots)
    repository.choose(Lamp)
    /* The tap's part: no network, so it works however long the app has been idle. */
    assertTrue(repository.showToggle())
    assertEquals(
      LightState("hue-1", "Lamp", isOn = true, available = true, pending = true),
      (repository.state.first() as SectionState.Ready).value,
    )
    assertEquals(false, control.on)
    /* The job's part. */
    repository.toggle()
    assertEquals(
      LightState("hue-1", "Lamp", isOn = true, available = true),
      (repository.state.first() as SectionState.Ready).value,
    )
  }

  @Test
  fun `a timeout reverts the switch and marks the light unavailable`() = runTest {
    val control = FakeLightControl(delayMs = 10_000)
    val repository = LightRepository(control, settings, snapshots)
    repository.choose(Lamp)
    repository.showToggle()
    repository.toggle()
    assertEquals(
      LightState("hue-1", "Lamp", isOn = false, available = false),
      (repository.state.first() as SectionState.Ready).value,
    )
  }

  @Test
  fun `a refused command reverts too`() = runTest {
    val control = FakeLightControl(refuse = true)
    val repository = LightRepository(control, settings, snapshots)
    repository.choose(Lamp)
    repository.showToggle()
    repository.toggle()
    assertEquals(false, (repository.state.first() as SectionState.Ready).value.available)
    assertEquals(false, control.on)
  }

  @Test
  fun `the button renders all four states`() {
    render(SectionState.Loading) { onNode(hasContentDescriptionEqualTo("Loading…")).assertExists() }
    render(SectionState.NeedsSetup(Section.Light)) {
      onNode(hasContentDescriptionEqualTo("Set up the light")).assertExists()
    }
    render(SectionState.Error("Broken")) { onNode(hasText("Broken")).assertExists() }
    render(SectionState.Ready(LightState("hue-1", "Lamp", isOn = true, available = true))) {
      onNode(hasContentDescriptionEqualTo("Turn Lamp off")).assertExists()
    }
    render(SectionState.Ready(LightState("hue-1", "Lamp", isOn = true, available = false))) {
      onNode(hasContentDescriptionEqualTo("Lamp can't be reached. Tap to try again")).assertExists()
    }
  }

  @Test
  fun `a toggle starts from the light's real state, not the last snapshot`() = runTest {
    val control = FakeLightControl(on = false)
    val repository = LightRepository(control, settings, snapshots)
    repository.choose(Lamp)
    /* The Hue remote switches the light on behind the widget's back. */
    control.on = true
    repository.showToggle()
    repository.toggle()
    assertEquals(false, control.on)
    assertEquals(
      SectionState.Ready(LightState("hue-1", "Lamp", isOn = false, available = true)),
      repository.state.first(),
    )
  }

  @Test
  fun `a periodic read reports a change only when the light changed`() = runTest {
    val control = FakeLightControl(on = false)
    val repository = LightRepository(control, settings, snapshots)
    repository.choose(Lamp)
    assertFalse(repository.refresh())
    control.on = true
    assertTrue(repository.refresh())
    assertFalse(repository.refresh())
  }

  @Test
  fun `without a chosen light a tap does nothing`() = runTest {
    val repository = LightRepository(FakeLightControl(), settings, snapshots)
    assertFalse(repository.showToggle())
  }

  private fun render(
    state: SectionState<LightState>,
    assertions: androidx.glance.appwidget.testing.unit.GlanceAppWidgetUnitTest.() -> Unit,
  ) =
    runGlanceAppWidgetUnitTest(timeout = 10.seconds) {
      setContext(ApplicationProvider.getApplicationContext())
      provideComposable { LightButton(state) }
      assertions()
    }
}
