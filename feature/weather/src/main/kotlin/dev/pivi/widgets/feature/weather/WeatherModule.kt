package dev.pivi.widgets.feature.weather

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import javax.inject.Singleton

/** The HTTP client. Only Open-Meteo uses the network, so the client lives with it. */
@Module
@InstallIn(SingletonComponent::class)
internal object WeatherModule {
  @Provides @Singleton fun httpClient(): HttpClient = HttpClient(Android) { openMeteoDefaults() }
}
