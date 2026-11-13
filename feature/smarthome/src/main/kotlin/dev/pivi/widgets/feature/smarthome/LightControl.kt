package dev.pivi.widgets.feature.smarthome

import androidx.activity.ComponentActivity
import dev.pivi.widgets.core.model.LightDevice

/** How far the Google Home APIs are set up. */
public enum class HomeAccess {
  /** This build was made without the Home APIs SDK (docs/SETUP-HOME-APIS.md). */
  SdkMissing,

  /** The owner has not granted this app access to the home, or revoked it. */
  NotGranted,

  /** Devices can be read and controlled. */
  Granted,
}

/**
 * The Home APIs as this app uses them: list on/off devices, read one, switch one. An interface on
 * purpose: one implementation per build (with and without the SDK) and a fake for the tests.
 */
internal interface LightControl {
  /** Where access stands. */
  suspend fun access(): HomeAccess

  /** Hooks the permission flow to [activity]; the SDK needs it before the activity starts. */
  fun register(activity: ComponentActivity)

  /** Shows Google's permission screen; `true` when access was granted. */
  suspend fun requestPermissions(): Boolean

  /** Every device in the home with the `OnOff` trait. */
  suspend fun devices(): List<LightDevice>

  /** Whether [id] is on, or `null` when the device is not found. */
  suspend fun isOn(id: String): Boolean?

  /** Switches [id]. Throws when the device or Google's cloud refuses. */
  suspend fun setOn(id: String, on: Boolean)
}
