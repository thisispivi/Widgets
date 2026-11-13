package dev.pivi.widgets.feature.health

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Binds whichever [SamsungHealthSource] this build compiled (with or without the SDK). */
@Module
@InstallIn(SingletonComponent::class)
internal interface HealthModule {
  @Binds fun healthSource(source: SamsungHealthSource): HealthSource
}
