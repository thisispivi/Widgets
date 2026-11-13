package dev.pivi.widgets.feature.smarthome

import android.content.Context
import androidx.activity.ComponentActivity
import com.google.home.FactoryRegistry
import com.google.home.Home
import com.google.home.HomeClient
import com.google.home.HomeConfig
import com.google.home.HomeException
import com.google.home.Id
import com.google.home.PermissionsResultStatus
import com.google.home.PermissionsState
import com.google.home.matter.standard.ColorTemperatureLightDevice
import com.google.home.matter.standard.DimmableLightDevice
import com.google.home.matter.standard.ExtendedColorLightDevice
import com.google.home.matter.standard.OnOff
import com.google.home.matter.standard.OnOffLightDevice
import com.google.home.matter.standard.OnOffPluginUnitDevice
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.core.common.IoDispatcher
import dev.pivi.widgets.core.model.LightDevice
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first

/*
 * Written against the Home APIs documentation (Initialize, Permissions, Device API, OnOff). The SDK
 * is not on a public repository, so CI compiles the other source set: build with the SDK in
 * third_party/home-apis before relying on this file (docs/SETUP-HOME-APIS.md).
 */

/**
 * The real Home APIs client. The SDK allows one `HomeClient` per process, hence the singleton, and
 * only the `OnOff` trait and the light and plug device types are registered.
 */
@Singleton
internal class HomeLightControl
@Inject
constructor(
  @param:ApplicationContext private val context: Context,
  @param:IoDispatcher private val io: CoroutineDispatcher,
) : LightControl {
  private val client: HomeClient by lazy {
    Home.getClient(
      context,
      HomeConfig(
        coroutineContext = io,
        factoryRegistry =
          FactoryRegistry(
            traits = listOf(OnOff),
            types =
              listOf(
                OnOffLightDevice,
                DimmableLightDevice,
                ColorTemperatureLightDevice,
                ExtendedColorLightDevice,
                OnOffPluginUnitDevice,
              ),
          ),
      ),
    )
  }

  override suspend fun access(): HomeAccess =
    try {
      val state =
        client.hasPermissions().first { it != PermissionsState.PERMISSIONS_STATE_UNINITIALIZED }
      if (state == PermissionsState.GRANTED) HomeAccess.Granted else HomeAccess.NotGranted
    } catch (_: HomeException) {
      HomeAccess.NotGranted
    }

  override fun register(activity: ComponentActivity) {
    client.registerActivityResultCallerForPermissions(activity)
  }

  override suspend fun requestPermissions(): Boolean =
    try {
      client.requestPermissions().status == PermissionsResultStatus.SUCCESS
    } catch (_: HomeException) {
      false
    }

  override suspend fun devices(): List<LightDevice> =
    client.devices().list().filter { it.has(OnOff) }.map { LightDevice(it.id.id, it.name) }

  override suspend fun isOn(id: String): Boolean? = onOff(id)?.onOff

  override suspend fun setOn(id: String, on: Boolean) {
    val trait = onOff(id) ?: throw IllegalStateException("Light not found")
    if (on) trait.on() else trait.off()
  }

  private suspend fun onOff(id: String): OnOff? =
    client.devices().itemFlow(Id(id)).first().trait(OnOff).first()
}
