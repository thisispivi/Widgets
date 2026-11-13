package dev.pivi.widgets.onboarding

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pivi.widgets.R
import dev.pivi.widgets.core.designsystem.PiviTheme
import dev.pivi.widgets.core.designsystem.PiviTopBar
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.feature.alarms.AlarmBlocker
import dev.pivi.widgets.feature.health.HealthAccess
import dev.pivi.widgets.feature.smarthome.HomeAccess
import kotlinx.coroutines.launch

/** Whether a section can show data, and if not, how bad it is. */
internal enum class SetupStatus {
  Ready,
  NotSetUp,
  Missing,
  /** The section would fail silently (an alarm that cannot ring): shown first and in red. */
  Blocking,
}

/** One onboarding row: a section, its status, a line of detail, and the label of its fix. */
internal data class SetupRow(
  val section: Section,
  val status: SetupStatus,
  val detail: String,
  val fixLabel: String?,
)

/** What each row's fix button does; the route wires them to permission launchers and screens. */
internal data class SetupActions(
  val onWeather: () -> Unit,
  val onCalendar: () -> Unit,
  val onAlarms: () -> Unit,
  val onHealth: () -> Unit,
  val onLight: () -> Unit,
)

/**
 * Onboarding: one row per widget section with its status and the button that fixes it. Widget
 * sections in a "needs setup" state deep-link here with their section [highlighted].
 */
@Composable
internal fun OnboardingRoute(
  highlighted: Section?,
  onOpenSettings: () -> Unit,
  onOpenWeatherLocation: () -> Unit,
  onOpenAlarms: () -> Unit,
  onOpenLightPicker: () -> Unit,
) {
  val context = LocalContext.current
  val viewModel: OnboardingViewModel = hiltViewModel()
  val rows by viewModel.rows.collectAsStateWithLifecycle()
  /* Permissions change in system screens; re-check whenever the owner comes back. */
  LifecycleResumeEffect(Unit) {
    viewModel.recheck()
    onPauseOrDispose {}
  }
  val calendarPermission =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      viewModel.permissionsChanged()
    }
  val healthPermissions =
    rememberLauncherForActivityResult(viewModel.health.permissionContract()) {
      viewModel.permissionsChanged()
    }
  val scope = rememberCoroutineScope()
  val notificationPermission =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      viewModel.permissionsChanged()
    }
  OnboardingScreen(
    rows = rows,
    highlighted = highlighted,
    actions =
      SetupActions(
        onWeather = onOpenWeatherLocation,
        onCalendar = { calendarPermission.launch(Manifest.permission.READ_CALENDAR) },
        onAlarms = {
          when (viewModel.alarmBlockers().firstOrNull()) {
            AlarmBlocker.Notifications ->
              notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            /* Only reported from Android 14, where this settings screen exists. */
            AlarmBlocker.FullScreen ->
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
                context.startActivity(
                  Intent(
                    Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                    "package:${context.packageName}".toUri(),
                  )
                )
            AlarmBlocker.ExactAlarms ->
              context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
            null -> onOpenAlarms()
          }
        },
        onHealth = {
          scope.launch {
            if (viewModel.health.access() == HealthAccess.Unavailable) {
              context.startActivity(
                Intent(Intent.ACTION_VIEW, "market://details?id=$HEALTH_CONNECT".toUri())
              )
            } else {
              healthPermissions.launch(viewModel.health.requestedPermissions())
            }
          }
        },
        onLight = {
          scope.launch {
            when (viewModel.light.access()) {
              HomeAccess.NotGranted -> {
                viewModel.light.requestPermissions()
                viewModel.permissionsChanged()
              }
              HomeAccess.Granted -> onOpenLightPicker()
              HomeAccess.SdkMissing -> Unit
            }
          }
        },
      ),
    onOpenSettings = onOpenSettings,
  )
}

@Composable
internal fun OnboardingScreen(
  rows: List<SetupRow>,
  highlighted: Section?,
  actions: SetupActions,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      PiviTopBar(
        title = stringResource(R.string.onboarding_title),
        actions = {
          TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.settings_title)) }
        },
      )
    },
  ) { padding ->
    LazyColumn(Modifier.padding(padding)) {
      items(rows, key = { it.section }) { row ->
        SetupRowItem(row, row.section == highlighted, actions)
      }
    }
  }
}

@Composable
private fun SetupRowItem(row: SetupRow, highlighted: Boolean, actions: SetupActions) {
  val colors = MaterialTheme.colorScheme
  ListItem(
    headlineContent = { Text(stringResource(row.section.title())) },
    supportingContent = {
      Text(
        text = row.detail,
        color = if (row.status == SetupStatus.Blocking) colors.error else colors.onSurfaceVariant,
      )
    },
    trailingContent = {
      if (row.fixLabel != null) {
        FilledTonalButton(onClick = actions.fix(row.section)) { Text(row.fixLabel) }
      }
    },
    colors =
      ListItemDefaults.colors(
        containerColor = if (highlighted) colors.secondaryContainer else colors.surface
      ),
  )
}

private fun SetupActions.fix(section: Section): () -> Unit =
  when (section) {
    Section.Weather -> onWeather
    Section.Calendar -> onCalendar
    Section.Alarms -> onAlarms
    Section.Health -> onHealth
    Section.Light -> onLight
  }

private fun Section.title(): Int =
  when (this) {
    Section.Weather -> R.string.section_weather
    Section.Calendar -> R.string.section_calendar
    Section.Alarms -> R.string.section_alarms
    Section.Health -> R.string.section_health
    Section.Light -> R.string.section_light
  }

/** The screen with one row in each status. */
@Preview
@Composable
private fun OnboardingScreenPreview() {
  PiviTheme {
    OnboardingScreen(
      rows =
        listOf(
          SetupRow(Section.Weather, SetupStatus.Ready, "Cagliari", "Change"),
          SetupRow(Section.Calendar, SetupStatus.Missing, "Calendar access is off", "Allow"),
        ),
      highlighted = Section.Calendar,
      actions = SetupActions({}, {}, {}, {}, {}),
      onOpenSettings = {},
    )
  }
}

private const val HEALTH_CONNECT = "com.google.android.apps.healthdata"
