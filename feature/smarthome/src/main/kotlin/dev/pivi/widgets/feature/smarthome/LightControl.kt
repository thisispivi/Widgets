package dev.pivi.widgets.feature.smarthome

import dev.pivi.widgets.core.model.LightDevice

/** Whether the app can reach and is paired with a Hue Bridge. */
public enum class BridgeAccess {
  /**
   * Android 17+ blocks connections to devices on the home network until the owner allows it; the
   * bridge then never answers.
   */
  NoLocalNetwork,

  /** No bridge yet, or it forgot this app: press its link button and pair. */
  NotPaired,

  /** Lights and rooms can be read and switched. */
  Paired,
}

/**
 * The lights as this app uses them: pair, list, read one, switch one. An interface on purpose: the
 * Hue Bridge in the app and a fake in the tests.
 */
internal interface LightControl {
  /** Where pairing stands. */
  suspend fun access(): BridgeAccess

  /**
   * Pairs with the bridge on the home network; `false` while its link button has not been pressed.
   * Throws when no bridge can be found.
   */
  suspend fun pair(): Boolean

  /** Every light and room the bridge knows. */
  suspend fun devices(): List<LightDevice>

  /** Whether [id] is on (for a room: any light in it), or `null` when it is not found. */
  suspend fun isOn(id: String): Boolean?

  /** Switches [id]. Throws when the bridge cannot be reached or refuses. */
  suspend fun setOn(id: String, on: Boolean)
}
