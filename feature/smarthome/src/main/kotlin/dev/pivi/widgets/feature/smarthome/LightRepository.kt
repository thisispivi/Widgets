package dev.pivi.widgets.feature.smarthome

import androidx.activity.ComponentActivity
import dev.pivi.widgets.core.common.catchingCancellable
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.datastore.SnapshotStore
import dev.pivi.widgets.core.model.LightDevice
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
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
 * The light in settings, through the Google Home APIs. The Hue bulb is a cloud-to-cloud device, so
 * a command can take seconds: the widget switches at once (optimistic), the command runs with a
 * 5-second limit, and a failure reverts the switch and marks the light unavailable.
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
        device == null || control.access() != HomeAccess.Granted ->
          SectionState.NeedsSetup(Section.Light)
        snapshot != null && snapshot.deviceId == device.id -> SectionState.Ready(snapshot)
        else -> SectionState.Loading
      }
    }

  /** Where Home APIs access stands. */
  public suspend fun access(): HomeAccess = control.access()

  /** Hooks the permission flow to [activity]; call it from `onCreate`. */
  public fun register(activity: ComponentActivity) {
    control.register(activity)
  }

  /** Shows Google's permission screen. */
  public suspend fun requestPermissions(): Boolean = control.requestPermissions().also { recheck() }

  /** Re-reads access for the widget. */
  public fun recheck() {
    checks.update { it + 1 }
  }

  /** The devices the owner can pick from; the Home APIs do not expose Google Home favourites. */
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
    if (control.access() != HomeAccess.Granted) return
    val previous = current(device)
    val isOn =
      withTimeoutOrNull(TIMEOUT) { catchingCancellable { control.isOn(device.id) }.getOrNull() }
    save(
      if (isOn != null) LightState(device.id, device.name, isOn, available = true)
      else previous.copy(available = false, pending = false)
    )
  }

  /**
   * Switches the light. [onOptimistic] runs after the new state is saved and before the command, so
   * the widget can redraw without waiting for Google's cloud.
   */
  public suspend fun toggle(onOptimistic: suspend () -> Unit) {
    val device = settings.settings.first().light ?: return
    val previous = current(device)
    val target = !previous.isOn
    save(previous.copy(isOn = target, pending = true))
    onOptimistic()
    val sent =
      withTimeoutOrNull(TIMEOUT) {
        catchingCancellable { control.setOn(device.id, target) }.isSuccess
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

  private companion object {
    const val KEY = "light"
    val TIMEOUT = 5.seconds
  }
}
