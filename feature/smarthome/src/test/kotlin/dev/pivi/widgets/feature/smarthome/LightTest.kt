package dev.pivi.widgets.feature.smarthome

import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescriptionEqualTo
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.datastore.SnapshotStore
import dev.pivi.widgets.core.model.HueBridge
import dev.pivi.widgets.core.model.LightDevice
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.core.testing.FakePreferencesDataStore
import dev.pivi.widgets.core.testing.fixedClock
import java.time.Clock
import java.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

  /** Every command that reached the bridge, by device id. */
  val sent = mutableListOf<String>()

  override suspend fun setOn(id: String, on: Boolean) {
    delay(delayMs)
    check(!refuse) { "refused" }
    sent += id
    this.on = on
  }
}

private val Lamp = LightDevice("hue-1", "Lamp")
private val Desk = LightDevice("hue-2", "Desk")
private val Home = HueBridge("192.168.1.57", "key", "001788fffe000001", "pin")

@RunWith(RobolectricTestRunner::class)
class LightTest {
  private val settings = SettingsRepository(FakePreferencesDataStore())
  private val snapshots = SnapshotStore(FakePreferencesDataStore())
  private val clock = fixedClock("2026-12-03T08:00")

  private fun repository(control: LightControl) =
    LightRepository(control, settings, snapshots, clock)

  /* Every test starts paired; a tap is bound to the bridge it was taken under. */
  private fun paired(test: suspend () -> Unit) = runTest {
    settings.setHueBridge(Home)
    test()
  }

  @Test
  fun `no device or no access needs setup`() = runTest {
    val control = FakeLightControl()
    val repository = repository(control)
    assertEquals(SectionState.NeedsSetup(Section.Light), repository.state.first())
    settings.setLight(Lamp)
    control.access = BridgeAccess.NotPaired
    assertEquals(SectionState.NeedsSetup(Section.Light), repository.state.first())
  }

  @Test
  fun `a toggle shows the new state before the light answers, then confirms it`() = paired {
    val control = FakeLightControl(delayMs = 1_000)
    val repository = repository(control)
    repository.choose(Lamp)
    /* The tap's part: no network, so it works however long the app has been idle. */
    val tap = checkNotNull(repository.showToggle())
    assertEquals(
      LightState("hue-1", "Lamp", isOn = true, available = true, pending = true),
      (repository.state.first() as SectionState.Ready).value,
    )
    assertEquals(false, control.on)
    /* The job's part. */
    repository.toggle(tap)
    assertEquals(
      LightState("hue-1", "Lamp", isOn = true, available = true),
      (repository.state.first() as SectionState.Ready).value,
    )
  }

  @Test
  fun `a timeout reverts the switch and marks the light unavailable`() = paired {
    val control = FakeLightControl(delayMs = 10_000)
    val repository = repository(control)
    repository.choose(Lamp)
    repository.toggle(checkNotNull(repository.showToggle()))
    assertEquals(
      LightState("hue-1", "Lamp", isOn = false, available = false),
      (repository.state.first() as SectionState.Ready).value,
    )
  }

  @Test
  fun `a refused command reverts too`() = paired {
    val control = FakeLightControl(refuse = true)
    val repository = repository(control)
    repository.choose(Lamp)
    repository.toggle(checkNotNull(repository.showToggle()))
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
  fun `a toggle starts from the light's real state, not the last snapshot`() = paired {
    val control = FakeLightControl(on = false)
    val repository = repository(control)
    repository.choose(Lamp)
    /* The Hue remote switches the light on behind the widget's back. */
    control.on = true
    repository.toggle(checkNotNull(repository.showToggle()))
    assertEquals(false, control.on)
    assertEquals(
      SectionState.Ready(LightState("hue-1", "Lamp", isOn = false, available = true)),
      repository.state.first(),
    )
  }

  @Test
  fun `a periodic read reports a change only when the light changed`() = runTest {
    val control = FakeLightControl(on = false)
    val repository = repository(control)
    repository.choose(Lamp)
    assertFalse(repository.refresh())
    control.on = true
    assertTrue(repository.refresh())
    assertFalse(repository.refresh())
  }

  @Test
  fun `without a chosen light a tap does nothing`() = runTest {
    val repository = repository(FakeLightControl())
    assertNull(repository.showToggle())
  }

  @Test
  fun `a tap queued for one light does not switch the light chosen since`() = paired {
    val control = FakeLightControl()
    val repository = repository(control)
    repository.choose(Lamp)
    val tap = checkNotNull(repository.showToggle())
    repository.choose(Desk)
    repository.toggle(tap)
    assertEquals(emptyList<String>(), control.sent)
  }

  @Test
  fun `a tap queued before pairing another bridge is dropped`() = paired {
    val control = FakeLightControl()
    val repository = repository(control)
    repository.choose(Lamp)
    val tap = checkNotNull(repository.showToggle())
    settings.setHueBridge(Home.copy(id = "ecb5fafffe096a2a", pin = "other"))
    repository.toggle(tap)
    assertEquals(emptyList<String>(), control.sent)
  }

  @Test
  fun `taps queued while offline expire instead of switching the light much later`() = paired {
    val control = FakeLightControl(on = false)
    val repository = repository(control)
    repository.choose(Lamp)
    val backlog = List(3) { checkNotNull(repository.showToggle()) }
    /* The network comes back ten minutes later; the widget shows the real state again. */
    val later =
      LightRepository(control, settings, snapshots, Clock.offset(clock, Duration.ofMinutes(10)))
    backlog.forEach { later.toggle(it) }
    assertEquals(emptyList<String>(), control.sent)
    assertEquals(
      LightState("hue-1", "Lamp", isOn = false, available = true),
      (later.state.first() as SectionState.Ready).value,
    )
  }

  @Test
  fun `a fresh backlog sends each tap once, in order`() = paired {
    val control = FakeLightControl(on = false)
    val repository = repository(control)
    repository.choose(Lamp)
    val backlog = List(2) { checkNotNull(repository.showToggle()) }
    backlog.forEach { repository.toggle(it) }
    assertEquals(listOf("hue-1", "hue-1"), control.sent)
    assertFalse(control.on)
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
