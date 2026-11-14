package dev.pivi.widgets.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pivi.widgets.R
import dev.pivi.widgets.core.designsystem.PiviTopBar
import dev.pivi.widgets.core.model.HealthProvider
import dev.pivi.widgets.core.model.TemperatureUnit
import java.time.DayOfWeek
import java.time.format.TextStyle

/** Settings: the per-section pickers, the health source, the unit and the first day of the week. */
@Composable
internal fun SettingsRoute(
  onBack: () -> Unit,
  onOpenWeatherLocation: () -> Unit,
  onOpenCalendars: () -> Unit,
  onOpenLight: () -> Unit,
) {
  val viewModel: SettingsViewModel = hiltViewModel()
  val settings by viewModel.state.collectAsStateWithLifecycle()
  val locale = LocalConfiguration.current.locales[0]
  Scaffold(
    modifier = Modifier.fillMaxSize(),
    topBar = { PiviTopBar(stringResource(R.string.settings_title), onBack = onBack) },
  ) { padding ->
    LazyColumn(Modifier.padding(padding)) {
      item {
        ListItem(
          headlineContent = { Text(stringResource(R.string.settings_weather_location)) },
          supportingContent = {
            Text(settings.location?.name ?: stringResource(R.string.settings_not_set))
          },
          modifier = Modifier.clickable(onClick = onOpenWeatherLocation),
        )
      }
      item {
        ListItem(
          headlineContent = { Text(stringResource(R.string.settings_calendars)) },
          supportingContent = {
            Text(
              settings.calendarIds?.let {
                pluralStringResource(R.plurals.settings_calendars_some, it.size, it.size)
              } ?: stringResource(R.string.settings_calendars_all)
            )
          },
          modifier = Modifier.clickable(onClick = onOpenCalendars),
        )
      }
      item {
        ListItem(
          headlineContent = { Text(stringResource(R.string.settings_holidays)) },
          supportingContent = { Text(stringResource(R.string.settings_holidays_detail)) },
          trailingContent = {
            Switch(checked = settings.showHolidays, onCheckedChange = viewModel::setShowHolidays)
          },
          modifier = Modifier.clickable { viewModel.setShowHolidays(!settings.showHolidays) },
        )
      }
      item {
        ListItem(
          headlineContent = { Text(stringResource(R.string.settings_light)) },
          supportingContent = {
            Text(settings.light?.name ?: stringResource(R.string.settings_not_set))
          },
          modifier = Modifier.clickable(onClick = onOpenLight),
        )
      }
      item {
        ListItem(
          headlineContent = { Text(stringResource(R.string.settings_health)) },
          supportingContent = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              HealthProvider.entries.forEach { provider ->
                FilterChip(
                  selected = settings.healthProvider == provider,
                  onClick = { viewModel.setHealthProvider(provider) },
                  label = { Text(stringResource(provider.label())) },
                )
              }
            }
          },
        )
      }
      item {
        ListItem(
          headlineContent = { Text(stringResource(R.string.settings_unit)) },
          supportingContent = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              TemperatureUnit.entries.forEach { unit ->
                FilterChip(
                  selected = settings.temperatureUnit == unit,
                  onClick = { viewModel.setUnit(unit) },
                  label = { Text(if (unit == TemperatureUnit.Celsius) "°C" else "°F") },
                )
              }
            }
          },
        )
      }
      item {
        ListItem(
          headlineContent = { Text(stringResource(R.string.settings_first_day)) },
          supportingContent = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = settings.firstDayOfWeek == null,
                onClick = { viewModel.setFirstDay(null) },
                label = { Text(stringResource(R.string.settings_first_day_locale)) },
              )
              listOf(DayOfWeek.MONDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY).forEach { day ->
                FilterChip(
                  selected = settings.firstDayOfWeek == day,
                  onClick = { viewModel.setFirstDay(day) },
                  label = { Text(day.getDisplayName(TextStyle.FULL, locale)) },
                )
              }
            }
          },
        )
      }
    }
  }
}

private fun HealthProvider.label(): Int =
  when (this) {
    HealthProvider.Auto -> R.string.settings_health_auto
    HealthProvider.SamsungHealth -> R.string.provider_samsung_health
    HealthProvider.HealthConnect -> R.string.provider_health_connect
  }
