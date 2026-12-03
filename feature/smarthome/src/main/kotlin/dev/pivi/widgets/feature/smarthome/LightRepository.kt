package dev.pivi.widgets.feature.smarthome

import android.util.Log
import dev.pivi.widgets.core.common.catchingCancellable
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.datastore.SnapshotStore
import dev.pivi.widgets.core.model.LightDevice
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import java.time.Clock
import java.time.Duration
import java.time.Instant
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
 * A widget tap as it was taken: the light and the paired bridge (by id and pinned certificate,
 * never its key) it was meant for, and when. The job that sends it later drops it if any of them
 * changed.
 */
internal data class Tap(
  val deviceId: String,
  val bridgeId: String,
  val pin: String,
  val at: Instant,
)

/**
 * The light in settings, through the Hue Bridge on the home network. The widget switches at once
 * (optimistic, [showToggle]); the command ([toggle]) runs with a 5-second limit in a job, and a
 * failure (away from home, bridge off) reverts the switch and marks the light unavailable.
 */
@Singleton
public class LightRepository
@Inject
internal constructor(
  private val control: LightControl,
  private val settings: SettingsRepository,
  private val snapshots: SnapshotStore,
  private val clock: Clock,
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

  /**
   * Re-reads the light's state (every 15 minutes, and after every toggle); `true` if it changed.
   */
  public suspend fun refresh(): Boolean {
    val device = settings.settings.first().light ?: return false
    if (control.access() != BridgeAccess.Paired) return false
    val previous = current(device)
    val isOn =
      withTimeoutOrNull(TIMEOUT) {
        catchingCancellable { control.isOn(device.id) }.onFailure(::logFailure).getOrNull()
      }
    return save(
      if (isOn != null) LightState(device.id, device.name, isOn, available = true)
      else previous.copy(available = false, pending = false)
    )
  }

  /**
   * Flips the light on the widget at once, before the bridge is asked: the switch the owner sees.
   * It needs no network, so it runs in the widget tap itself. The tap to hand to [toggle], or
   * `null` when no light is chosen or no bridge paired.
   */
  internal suspend fun showToggle(): Tap? {
    val current = settings.settings.first()
    val device = current.light
    val bridge = current.hueBridge
    if (device == null || bridge == null) return null
    val shown = current(device)
    save(shown.copy(isOn = !shown.isOn, pending = true))
    return Tap(device.id, bridge.id, bridge.pin, clock.instant())
  }

  /**
   * Switches the light at the bridge to the opposite of its real state, read first: the remote or
   * the Hue app may have switched it since the widget last looked. Without an answer it aims for
   * what [showToggle] drew. A failure (away from home, bridge off) reverts the switch and marks the
   * light unavailable.
   *
   * A [tap] for another light or bridge than the current ones, or older than two minutes (queued
   * while the phone had no network), is not sent: switching a light the owner no longer means, or
   * long after the tap, is worse than a lost tap. The widget then shows the light's real state.
   */
  internal suspend fun toggle(tap: Tap) {
    val current = settings.settings.first()
    val device = current.light
    val bridge = current.hueBridge
    val stale =
      device?.id != tap.deviceId ||
        bridge?.id != tap.bridgeId ||
        bridge.pin != tap.pin ||
        Duration.between(tap.at, clock.instant()) > TAP_LIFETIME
    if (device == null || stale) {
      refresh()
      return
    }
    val drawn = current(device)
    val actual =
      withTimeoutOrNull(TIMEOUT) {
        catchingCancellable { control.isOn(device.id) }.onFailure(::logFailure).getOrNull()
      }
    val target = actual?.let { !it } ?: drawn.isOn
    val sent =
      withTimeoutOrNull(TIMEOUT) {
        catchingCancellable { control.setOn(device.id, target) }.onFailure(::logFailure).isSuccess
      }
    if (sent == true) {
      refresh()
    } else {
      save(drawn.copy(isOn = !target, available = false, pending = false))
    }
  }

  private suspend fun current(device: LightDevice): LightState =
    snapshots.flow(KEY, LightState.serializer()).first()?.takeIf { it.deviceId == device.id }
      ?: LightState(device.id, device.name, isOn = false, available = true)

  private suspend fun save(state: LightState): Boolean =
    snapshots.save(KEY, LightState.serializer(), state)

  /*
   * The bridge is a device at home, not a server: say why a command did not reach it, by the
   * error's type only. Its message can be the request URL, which carries the bridge's key.
   */
  private fun logFailure(error: Throwable) {
    Log.w(TAG, "Hue Bridge unreachable: ${error::class.simpleName}")
  }

  private companion object {
    const val TAG = "PiviLight"
    const val KEY = "light"
    val TIMEOUT = 5.seconds
    const val PAIR_ATTEMPTS = 30
    val PAIR_INTERVAL = 1.seconds
    val TAP_LIFETIME: Duration = Duration.ofMinutes(2)
  }
}
