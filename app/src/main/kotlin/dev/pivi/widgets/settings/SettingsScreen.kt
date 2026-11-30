package dev.pivi.widgets.settings

import android.annotation.SuppressLint
import android.content.Intent
import android.provider.Settings as SystemSettings
import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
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
import dev.pivi.widgets.core.designsystem.IconDisc
import dev.pivi.widgets.core.designsystem.PiviTheme
import dev.pivi.widgets.core.designsystem.R as DesignR
import dev.pivi.widgets.core.designsystem.ScreenHeader
import dev.pivi.widgets.core.designsystem.SectionLabel
import dev.pivi.widgets.core.designsystem.Tone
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
  val avatar by viewModel.avatar.collectAsStateWithLifecycle()
  val context = LocalContext.current
  /* The exemption is granted in a system dialog; re-read it whenever the screen comes back. */
  LifecycleResumeEffect(Unit) {
    viewModel.recheckBattery()
    onPauseOrDispose {}
  }
  SettingsScreen(
    settings = settings,
    unrestricted = unrestricted,
    avatar = avatar,
    buildLine = viewModel.buildLine,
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
 * Settings: a header, the battery banner while updates can be paused, then three glass groups of
 * icon rows: where the data comes from, how it is shown, and the app itself.
 */
@Composable
internal fun SettingsScreen(
  settings: Settings,
  unrestricted: Boolean,
  avatar: ImageBitmap?,
  buildLine: String,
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
      ScreenHeader(
        title = stringResource(R.string.settings_title),
        subtitle = stringResource(R.string.settings_intro),
      )
    }
    if (!unrestricted) item { BackgroundBanner(actions.onUnrestrict) }
    item {
      Group(R.string.settings_group_sources) {
        SettingRow(
          DesignR.drawable.ic_location_on,
          R.string.settings_weather_location,
          settings.location?.name ?: stringResource(R.string.settings_not_set),
          onClick = actions.onOpenWeatherLocation,
        )
        SettingRow(
          DesignR.drawable.ic_event,
          R.string.settings_calendars,
          settings.calendarIds?.let {
            pluralStringResource(R.plurals.settings_calendars_some, it.size, it.size)
          } ?: stringResource(R.string.settings_calendars_all),
          onClick = actions.onOpenCalendars,
        )
        SettingRow(
          DesignR.drawable.ic_event,
          R.string.settings_holidays,
          stringResource(R.string.settings_holidays_detail),
          onClick = { actions.onShowHolidays(!settings.showHolidays) },
          trailing = {
            Switch(checked = settings.showHolidays, onCheckedChange = actions.onShowHolidays)
          },
        )
        SettingRow(
          DesignR.drawable.ic_bulb_on,
          R.string.settings_light,
          settings.light?.name ?: stringResource(R.string.settings_not_set),
          onClick = actions.onOpenLight,
        )
        Chips(
          DesignR.drawable.ic_h_directions_walk,
          R.string.settings_health,
          HealthProvider.entries,
          settings.healthProvider,
          { stringResource(it.label()) },
          actions.onHealthProvider,
        )
      }
    }
    item {
      Group(R.string.settings_group_display) {
        Chips(
          DesignR.drawable.ic_thermostat,
          R.string.settings_unit,
          TemperatureUnit.entries,
          settings.temperatureUnit,
          { if (it == TemperatureUnit.Celsius) "°C" else "°F" },
          actions.onUnit,
        )
        Chips(
          DesignR.drawable.ic_event,
          R.string.settings_first_day,
          listOf(null, DayOfWeek.MONDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
          settings.firstDayOfWeek,
          {
            it?.getDisplayName(TextStyle.FULL, locale)
              ?: stringResource(R.string.settings_first_day_locale)
          },
          actions.onFirstDay,
        )
      }
    }
    item { About(unrestricted, actions) }
    item { AboutCard(avatar, buildLine) }
  }
}

/*
 * Shown only while battery optimization can freeze the widgets: the one setting that decides
 * whether they keep refreshing, so it comes first and in the attention color.
 */
@Composable
private fun BackgroundBanner(onAllow: () -> Unit) {
  GlassCard(modifier = Modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      IconDisc(DesignR.drawable.ic_battery, Tone.Attention)
      Column(Modifier.weight(1f).padding(start = 14.dp)) {
        Text(
          stringResource(R.string.settings_background),
          style = MaterialTheme.typography.titleMedium,
        )
        Text(
          stringResource(R.string.settings_background_optimized),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    Button(onClick = onAllow, modifier = Modifier.align(Alignment.End).padding(top = 12.dp)) {
      Text(stringResource(R.string.settings_background_allow))
    }
  }
}

@Composable
private fun About(unrestricted: Boolean, actions: SettingsActions) {
  val uri = LocalUriHandler.current
  Group(R.string.settings_group_app) {
    if (unrestricted) {
      SettingRow(
        DesignR.drawable.ic_battery,
        R.string.settings_background,
        stringResource(R.string.settings_background_unrestricted),
      )
    }
    SettingRow(
      DesignR.drawable.ic_menu_book,
      R.string.settings_guide,
      stringResource(R.string.settings_guide_detail),
      onClick = { uri.openUri(GUIDE_URL) },
    )
    FilledTonalButton(
      onClick = actions.onRefresh,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
      Icon(
        painterResource(DesignR.drawable.ic_refresh),
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Text(stringResource(R.string.settings_refresh), Modifier.padding(start = 8.dp))
    }
  }
}

@Composable
private fun Group(title: Int, content: @Composable ColumnScope.() -> Unit) {
  GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 8.dp) {
    SectionLabel(
      stringResource(title),
      Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp),
    )
    content()
  }
}

/* One setting: its icon, its name, its current value; a chevron when it opens another screen. */
@Composable
private fun SettingRow(
  @DrawableRes icon: Int,
  title: Int,
  value: String,
  onClick: (() -> Unit)? = null,
  trailing: (@Composable () -> Unit)? = null,
) {
  ListItem(
    leadingContent = { IconDisc(icon, Tone.Neutral, size = ROW_ICON) },
    headlineContent = { Text(stringResource(title)) },
    supportingContent = { Text(value) },
    trailingContent =
      trailing
        ?: onClick?.let {
          {
            Icon(
              painterResource(DesignR.drawable.ic_chevron_right),
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        },
    modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
  )
}

@Composable
private fun <T> Chips(
  @DrawableRes icon: Int,
  title: Int,
  options: List<T>,
  selected: T,
  label: @Composable (T) -> String,
  onPick: (T) -> Unit,
) {
  ListItem(
    leadingContent = { IconDisc(icon, Tone.Neutral, size = ROW_ICON) },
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

private val ROW_ICON = 40.dp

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
      avatar = null,
      buildLine = "v3.1.0 · abc1234 · 30 Nov 2026",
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
