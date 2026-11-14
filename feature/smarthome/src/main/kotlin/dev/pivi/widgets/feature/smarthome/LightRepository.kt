package dev.pivi.widgets.feature.smarthome

import android.util.Log
import dev.pivi.widgets.core.common.catchingCancellable
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.datastore.SnapshotStore
import dev.pivi.widgets.core.model.LightDevice
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable

/**
 * The light as the widget shows it.
 *
 * @property available the last command or read reached the light; `false` after a timeout, a
 *   refusal or revoked access, with [isOn] left at the last known state.
 * @property pending a toggle is on its way; the chip already shows the new state.
 */
@Serializable
public data class LightState(
  val deviceId: String,
  val name: String,
  val isOn: Boolean,
  val available: Boolean,
  val pending: Boolean = false,
)

/**
 * The light in settings, through the Hue Bridge on the home network. The widget switches at once
 * (optimistic), the command runs with a 5-second limit, and a failure (away from home, bridge off)
 * reverts the switch and marks the light unavailable.
 */
@Singleton
public class LightRepository
@Inject
internal constructor(
  private val control: LightControl,
  private val settings: SettingsRepository,
  private val snapshots: SnapshotStore,
) {
  private val checks = MutableStateFlow(0)

  /** What the widget's light button renders. */
  public val state: Flow<SectionState<LightState>> =
    combine(settings.settings, snapshots.flow(KEY, LightState.serializer()), checks) {
      settings,
      snapshot,
      _ ->
      val device = settings.light
      when {
        device == null || control.access() != BridgeAccess.Paired ->
          SectionState.NeedsSetup(Section.Light)
        snapshot != null && snapshot.deviceId == device.id -> SectionState.Ready(snapshot)
        else -> SectionState.Loading
      }
    }

  /** Where pairing with the Hue Bridge stands. */
  public suspend fun access(): BridgeAccess = control.access()

  /**
   * Pairs with the Hue Bridge. The owner presses its link button, then the app has about 30
   * seconds; this keeps asking until then. `false` when the button was not pressed in time or no
   * bridge was found.
   */
  public suspend fun pair(): Boolean {
    repeat(PAIR_ATTEMPTS) {
      if (catchingCancellable { control.pair() }.getOrNull() == true) {
        recheck()
        return true
      }
      delay(PAIR_INTERVAL)
    }
    return false
  }

  /** Forgets the bridge and the light, so the widget asks to pair again. */
  public suspend fun forget() {
    settings.setHueBridge(null)
    settings.setLight(null)
    recheck()
  }

  /** Re-reads access for the widget. */
  public fun recheck() {
    checks.update { it + 1 }
  }

  /** The lights and rooms the owner can pick from. */
  public suspend fun devices(): Result<List<LightDevice>> = catchingCancellable {
    control.devices()
  }

  /** Saves [device] as the light and reads its state. */
  public suspend fun choose(device: LightDevice) {
    settings.setLight(device)
    refresh()
  }

  /** Re-reads the light's state (hourly, and after every toggle). */
  public suspend fun refresh() {
    val device = settings.settings.first().light ?: return
    if (control.access() != BridgeAccess.Paired) return
    val previous = current(device)
    val isOn =
      withTimeoutOrNull(TIMEOUT) {
        catchingCancellable { control.isOn(device.id) }.onFailure(::logFailure).getOrNull()
      }
    save(
      if (isOn != null) LightState(device.id, device.name, isOn, available = true)
      else previous.copy(available = false, pending = false)
    )
  }

  /**
   * Switches the light. [onOptimistic] runs after the new state is saved and before the command, so
   * the widget can redraw without waiting for the bridge.
   */
  public suspend fun toggle(onOptimistic: suspend () -> Unit) {
    val device = settings.settings.first().light ?: return
    /*
     * The remote or the Hue app may have switched the light since the last read, so ask the bridge
     * first (a local request, a few milliseconds); the snapshot is the fallback.
     */
    val actual =
      withTimeoutOrNull(TIMEOUT) {
        catchingCancellable { control.isOn(device.id) }.onFailure(::logFailure).getOrNull()
      }
    val previous = current(device).let { if (actual != null) it.copy(isOn = actual) else it }
    val target = !previous.isOn
    save(previous.copy(isOn = target, pending = true))
    onOptimistic()
    val sent =
      withTimeoutOrNull(TIMEOUT) {
        catchingCancellable { control.setOn(device.id, target) }.onFailure(::logFailure).isSuccess
      }
    if (sent == true) {
      refresh()
    } else {
      save(previous.copy(available = false, pending = false))
    }
  }

  private suspend fun current(device: LightDevice): LightState =
    snapshots.flow(KEY, LightState.serializer()).first()?.takeIf { it.deviceId == device.id }
      ?: LightState(device.id, device.name, isOn = false, available = true)

  private suspend fun save(state: LightState) {
    snapshots.save(KEY, LightState.serializer(), state)
  }

  /* The bridge is a device at home, not a server: say why a command did not reach it. */
  private fun logFailure(error: Throwable) {
    Log.w(TAG, "Hue Bridge unreachable: $error")
  }

  private companion object {
    const val TAG = "PiviLight"
    const val KEY = "light"
    val TIMEOUT = 5.seconds
    const val PAIR_ATTEMPTS = 30
    val PAIR_INTERVAL = 1.seconds
  }
}
