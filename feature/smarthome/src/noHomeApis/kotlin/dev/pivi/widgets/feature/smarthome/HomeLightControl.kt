package dev.pivi.widgets.feature.smarthome

import androidx.activity.ComponentActivity
import dev.pivi.widgets.core.model.LightDevice
import javax.inject.Inject

/**
 * The build without the Home APIs SDK: everything reports [HomeAccess.SdkMissing], so onboarding
 * points to docs/SETUP-HOME-APIS.md instead of the light failing at runtime.
 */
internal class HomeLightControl @Inject constructor() : LightControl {
  override suspend fun access(): HomeAccess = HomeAccess.SdkMissing

  override fun register(activity: ComponentActivity) = Unit

  override suspend fun requestPermissions(): Boolean = false

  override suspend fun devices(): List<LightDevice> = emptyList()

  override suspend fun isOn(id: String): Boolean? = null

  override suspend fun setOn(id: String, on: Boolean): Unit =
    throw UnsupportedOperationException("Built without the Home APIs SDK")
}
