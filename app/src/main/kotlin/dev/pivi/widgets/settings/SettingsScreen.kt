package dev.pivi.widgets.settings

import android.annotation.SuppressLint
import android.content.Intent
import android.provider.Settings as SystemSettings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pivi.widgets.R
import dev.pivi.widgets.core.designsystem.GlassCard
import dev.pivi.widgets.core.designsystem.PiviTheme
import dev.pivi.widgets.core.model.HealthProvider
import dev.pivi.widgets.core.model.Settings
import dev.pivi.widgets.core.model.TemperatureUnit
import java.time.DayOfWeek
import java.time.format.TextStyle

/** Settings with its view model. */
@Composable
internal fun SettingsRoute(
  contentPadding: PaddingValues,
  onOpenWeatherLocation: () -> Unit,
  onOpenCalendars: () -> Unit,
  onOpenLight: () -> Unit,
) {
  val viewModel: SettingsViewModel = hiltViewModel()
  val settings by viewModel.state.collectAsStateWithLifecycle()
  val unrestricted by viewModel.unrestricted.collectAsStateWithLifecycle()
  val context = LocalContext.current
  /* The exemption is granted in a system dialog; re-read it whenever the screen comes back. */
  LifecycleResumeEffect(Unit) {
    viewModel.recheckBattery()
    onPauseOrDispose {}
  }
  SettingsScreen(
    settings = settings,
    unrestricted = unrestricted,
    contentPadding = contentPadding,
    actions =
      SettingsActions(
        onOpenWeatherLocation = onOpenWeatherLocation,
        onOpenCalendars = onOpenCalendars,
        onOpenLight = onOpenLight,
        onShowHolidays = viewModel::setShowHolidays,
        onHealthProvider = viewModel::setHealthProvider,
        onUnit = viewModel::setUnit,
        onFirstDay = viewModel::setFirstDay,
        onRefresh = viewModel::refreshNow,
        onUnrestrict = { context.startActivity(unrestrictIntent(context.packageName)) },
      ),
  )
}

/**
 * Settings in three glass groups: what the widgets show, how they show it, and the app itself with
 * a refresh button and the version.
 */
@Composable
internal fun SettingsScreen(
  settings: Settings,
  unrestricted: Boolean,
  contentPadding: PaddingValues,
  actions: SettingsActions,
  modifier: Modifier = Modifier,
) {
  val locale = LocalConfiguration.current.locales[0]
  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Group(R.string.settings_group_sources) {
        ListItem(
          headlineContent = { Text(stringResource(R.string.settings_weather_location)) },
          supportingContent = {
            Text(settings.location?.name ?: stringResource(R.string.settings_not_set))
          },
          modifier = Modifier.clickable(onClick = actions.onOpenWeatherLocation),
        )
        ListItem(
          headlineContent = { Text(stringResource(R.string.settings_calendars)) },
          supportingContent = {
            Text(
              settings.calendarIds?.let {
                pluralStringResource(R.plurals.settings_calendars_some, it.size, it.size)
              } ?: stringResource(R.string.settings_calendars_all)
            )
          },
          modifier = Modifier.clickable(onClick = actions.onOpenCalendars),
        )
        ListItem(
          headlineContent = { Text(stringResource(R.string.settings_holidays)) },
          supportingContent = { Text(stringResource(R.string.settings_holidays_detail)) },
          trailingContent = {
            Switch(checked = settings.showHolidays, onCheckedChange = actions.onShowHolidays)
          },
          modifier = Modifier.clickable { actions.onShowHolidays(!settings.showHolidays) },
        )
        ListItem(
          headlineContent = { Text(stringResource(R.string.settings_light)) },
          supportingContent = {
            Text(settings.light?.name ?: stringResource(R.string.settings_not_set))
          },
          modifier = Modifier.clickable(onClick = actions.onOpenLight),
        )
        Chips(
          R.string.settings_health,
          HealthProvider.entries,
          settings.healthProvider,
          {
            stringResource(it.label())
          },
        ) {
          actions.onHealthProvider(it)
        }
      }
    }
    item {
      Group(R.string.settings_group_display) {
        Chips(
          R.string.settings_unit,
          TemperatureUnit.entries,
          settings.temperatureUnit,
          {
            if (it == TemperatureUnit.Celsius) "°C" else "°F"
          },
        ) {
          actions.onUnit(it)
        }
        Chips(
          R.string.settings_first_day,
          listOf(null, DayOfWeek.MONDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
          settings.firstDayOfWeek,
          {
            it?.getDisplayName(TextStyle.FULL, locale)
              ?: stringResource(R.string.settings_first_day_locale)
          },
        ) {
          actions.onFirstDay(it)
        }
      }
    }
    item { About(unrestricted, actions) }
  }
}

@Composable
private fun About(unrestricted: Boolean, actions: SettingsActions) {
  val uri = LocalUriHandler.current
  val context = LocalContext.current
  val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
  Group(R.string.settings_group_app) {
    ListItem(
      headlineContent = { Text(stringResource(R.string.settings_background)) },
      supportingContent = {
        Text(
          stringResource(
            if (unrestricted) R.string.settings_background_unrestricted
            else R.string.settings_background_optimized
          )
        )
      },
      trailingContent = {
        if (!unrestricted) {
          FilledTonalButton(onClick = actions.onUnrestrict) {
            Text(stringResource(R.string.settings_background_allow))
          }
        }
      },
    )
    ListItem(
      headlineContent = { Text(stringResource(R.string.app_name)) },
      supportingContent = {
        Text(stringResource(R.string.settings_version, version))
      },
    )
    ListItem(
      headlineContent = { Text(stringResource(R.string.settings_guide)) },
      supportingContent = { Text(stringResource(R.string.settings_guide_detail)) },
      modifier = Modifier.clickable { uri.openUri(GUIDE_URL) },
    )
    FilledTonalButton(
      onClick = actions.onRefresh,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
      Text(stringResource(R.string.settings_refresh))
    }
  }
}

@Composable
private fun Group(title: Int, content: @Composable ColumnScope.() -> Unit) {
  GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 8.dp) {
    Text(
      stringResource(title),
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
    content()
  }
}

@Composable
private fun <T> Chips(
  title: Int,
  options: List<T>,
  selected: T,
  label: @Composable (T) -> String,
  onPick: (T) -> Unit,
) {
  ListItem(
    headlineContent = { Text(stringResource(title)) },
    supportingContent = {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
          FilterChip(
            selected = option == selected,
            onClick = { onPick(option) },
            label = { Text(label(option)) },
          )
        }
      }
    },
  )
}

private fun HealthProvider.label(): Int =
  when (this) {
    HealthProvider.Auto -> R.string.settings_health_auto
    HealthProvider.SamsungHealth -> R.string.provider_samsung_health
    HealthProvider.HealthConnect -> R.string.provider_health_connect
  }

private const val GUIDE_URL = "https://github.com/thisispivi/Widgets/blob/main/docs/GUIDE.md"

/** Settings with a place and a light chosen. */
@Preview
@Composable
private fun SettingsScreenPreview() {
  PiviTheme {
    SettingsScreen(
      settings = Settings(),
      unrestricted = false,
      contentPadding = PaddingValues(16.dp),
      actions = SettingsActions({}, {}, {}, {}, {}, {}, {}, {}, {}),
    )
  }
}

/*
 * Lint's BatteryLife check is about Play policy, which limits this dialog to apps that need it. The
 * app is installed from GitHub, and it is the case the dialog exists for: a widget that must keep
 * refreshing while its app is never opened.
 */
@SuppressLint("BatteryLife")
private fun unrestrictIntent(packageName: String): Intent =
  Intent(SystemSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:$packageName".toUri())
