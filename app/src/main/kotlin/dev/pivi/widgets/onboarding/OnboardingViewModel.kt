package dev.pivi.widgets.onboarding

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.R
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.feature.calendar.CalendarRepository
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
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

  /** Re-reads permission states. */
  fun recheck() {
    checks.update { it + 1 }
  }

  /** A permission was granted or denied: re-read, start the jobs it unlocks, and redraw. */
  fun permissionsChanged() {
    recheck()
    scheduler.scheduleAll()
    calendar.invalidate()
    viewModelScope.launch { refresher.refresh() }
  }

  private fun string(id: Int): String = context.getString(id)

  private companion object {
    const val STOP_TIMEOUT_MS = 5_000L
  }
}
