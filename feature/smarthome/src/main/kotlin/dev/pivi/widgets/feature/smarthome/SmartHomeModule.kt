package dev.pivi.widgets.feature.smarthome

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Binds whichever [HomeLightControl] this build compiled (with or without the SDK). */
@Module
@InstallIn(SingletonComponent::class)
internal interface SmartHomeModule {
  @Binds fun lightControl(control: HomeLightControl): LightControl
}
