package dev.pivi.widgets.onboarding

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.R
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.feature.alarms.AlarmBlocker
import dev.pivi.widgets.feature.alarms.AlarmRepository
import dev.pivi.widgets.feature.calendar.CalendarRepository
import dev.pivi.widgets.feature.health.HealthAccess
import dev.pivi.widgets.feature.health.HealthRepository
import dev.pivi.widgets.feature.smarthome.HomeAccess
import dev.pivi.widgets.feature.smarthome.LightRepository
import dev.pivi.widgets.refresh.RefreshScheduler
import dev.pivi.widgets.widgets.WidgetRefresher
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Each section's setup status, re-read when the owner returns from a system screen. */
@HiltViewModel
internal class OnboardingViewModel
@Inject
constructor(
  @param:ApplicationContext private val context: Context,
  settings: SettingsRepository,
  private val calendar: CalendarRepository,
  private val alarms: AlarmRepository,
  internal val health: HealthRepository,
  internal val light: LightRepository,
  private val scheduler: RefreshScheduler,
  private val refresher: WidgetRefresher,
) : ViewModel() {
  private val checks = MutableStateFlow(0)

  val rows: StateFlow<List<SetupRow>> =
    combine(settings.settings, checks) { settings, _ ->
        listOf(
          settings.location?.let {
            SetupRow(Section.Weather, SetupStatus.Ready, it.name, string(R.string.setup_change))
          }
            ?: SetupRow(
              Section.Weather,
              SetupStatus.NotSetUp,
              string(R.string.setup_weather_missing),
              string(R.string.setup_choose),
            ),
          if (calendar.hasPermission()) {
            SetupRow(
              Section.Calendar,
              SetupStatus.Ready,
              string(R.string.setup_calendar_ready),
              null,
            )
          } else {
            SetupRow(
              Section.Calendar,
              SetupStatus.Missing,
              string(R.string.setup_calendar_missing),
              string(R.string.setup_allow),
            )
          },
          alarmRow(),
          healthRow(health.access()),
          lightRow(light.access(), settings.light?.name),
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

  /** What stops alarms from ringing, most important first. */
  fun alarmBlockers(): List<AlarmBlocker> = alarms.blockers().sortedBy { it.ordinal }

  private fun alarmRow(): SetupRow {
    val (status, detail, fix) =
      when (alarmBlockers().firstOrNull()) {
        AlarmBlocker.Notifications ->
          Triple(SetupStatus.Blocking, R.string.setup_alarms_notifications, R.string.setup_allow)
        AlarmBlocker.FullScreen ->
          Triple(SetupStatus.Blocking, R.string.setup_alarms_full_screen, R.string.setup_allow)
        AlarmBlocker.ExactAlarms ->
          Triple(SetupStatus.Blocking, R.string.setup_alarms_exact, R.string.setup_allow)
        null -> Triple(SetupStatus.Ready, R.string.setup_alarms_ready, R.string.setup_open)
      }
    return SetupRow(Section.Alarms, status, string(detail), string(fix))
  }

  private fun healthRow(access: HealthAccess): SetupRow {
    val (status, detail, fix) =
      when (access) {
        HealthAccess.Unavailable ->
          Triple(SetupStatus.NotSetUp, R.string.setup_health_unavailable, R.string.setup_install)
        HealthAccess.NotGranted ->
          Triple(SetupStatus.Missing, R.string.setup_health_missing, R.string.setup_allow)
        HealthAccess.ForegroundOnly ->
          Triple(SetupStatus.Missing, R.string.setup_health_foreground, R.string.setup_allow)
        HealthAccess.Full -> Triple(SetupStatus.Ready, R.string.setup_health_ready, null)
      }
    return SetupRow(Section.Health, status, string(detail), fix?.let(::string))
  }

  private fun lightRow(access: HomeAccess, chosen: String?): SetupRow {
    val (status, detail, fix) =
      when {
        access == HomeAccess.SdkMissing ->
          Triple(SetupStatus.NotSetUp, string(R.string.setup_light_sdk_missing), null)
        access == HomeAccess.NotGranted ->
          Triple(
            SetupStatus.Missing,
            string(R.string.setup_light_not_granted),
            R.string.setup_allow,
          )
        chosen == null ->
          Triple(SetupStatus.NotSetUp, string(R.string.setup_light_choose), R.string.setup_choose)
        else -> Triple(SetupStatus.Ready, chosen, R.string.setup_change)
      }
    return SetupRow(Section.Light, status, detail, fix?.let(::string))
  }

  /** Re-reads permission states. */
  fun recheck() {
    checks.update { it + 1 }
  }

  /** A permission was granted or denied: re-read, start the jobs it unlocks, and redraw. */
  fun permissionsChanged() {
    recheck()
    alarms.recheck()
    health.recheck()
    light.recheck()
    calendar.invalidate()
    viewModelScope.launch {
      scheduler.scheduleAll()
      health.refresh()
      refresher.refresh()
    }
  }

  private fun string(id: Int): String = context.getString(id)

  private companion object {
    const val STOP_TIMEOUT_MS = 5_000L
  }
}
