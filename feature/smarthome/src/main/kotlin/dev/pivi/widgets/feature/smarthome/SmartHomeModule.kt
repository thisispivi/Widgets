package dev.pivi.widgets.feature.smarthome

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Binds the Hue Bridge as the light control; tests use a fake instead. */
@Module
@InstallIn(SingletonComponent::class)
internal interface SmartHomeModule {
  @Binds fun lightControl(control: HueBridgeControl): LightControl
}
