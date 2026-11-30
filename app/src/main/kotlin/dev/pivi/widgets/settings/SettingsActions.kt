package dev.pivi.widgets.settings

import dev.pivi.widgets.core.model.HealthProvider
import dev.pivi.widgets.core.model.TemperatureUnit
import java.time.DayOfWeek

/** What the settings rows do; the route wires them to the view model and the pickers. */
internal data class SettingsActions(
  val onOpenWeatherLocation: () -> Unit,
  val onOpenCalendars: () -> Unit,
  val onOpenLight: () -> Unit,
  val onShowHolidays: (Boolean) -> Unit,
  val onHealthProvider: (HealthProvider) -> Unit,
  val onUnit: (TemperatureUnit) -> Unit,
  val onFirstDay: (DayOfWeek?) -> Unit,
  val onRefresh: () -> Unit,
  val onUnrestrict: () -> Unit,
)
