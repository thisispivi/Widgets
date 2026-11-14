package dev.pivi.widgets.widgets

import android.content.Context
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.pivi.widgets.feature.calendar.CalendarRepository
import dev.pivi.widgets.feature.health.HealthRepository
import dev.pivi.widgets.feature.mail.MailRepository
import dev.pivi.widgets.feature.smarthome.LightRepository
import dev.pivi.widgets.feature.weather.WeatherRepository
import java.time.Clock

/** The repositories the widgets read; Glance code cannot be injected, so it asks Hilt here. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface WidgetsEntryPoint {
  fun weather(): WeatherRepository

  fun calendar(): CalendarRepository

  fun health(): HealthRepository

  fun light(): LightRepository

  fun mail(): MailRepository

  fun clock(): Clock
}

/** The repositories, from any context a widget is given. */
internal fun Context.widgetRepositories(): WidgetsEntryPoint =
  EntryPointAccessors.fromApplication(this)
