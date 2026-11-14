package dev.pivi.widgets.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.model.HealthProvider
import dev.pivi.widgets.core.model.Settings
import dev.pivi.widgets.core.model.TemperatureUnit
import dev.pivi.widgets.feature.health.HealthRepository
import dev.pivi.widgets.refresh.RefreshScheduler
import dev.pivi.widgets.widgets.WidgetRefresher
import java.time.DayOfWeek
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Saves the settings that live on this screen and redraws the widget after each change. */
@HiltViewModel
internal class SettingsViewModel
@Inject
constructor(
  private val settings: SettingsRepository,
  private val health: HealthRepository,
  private val scheduler: RefreshScheduler,
  private val refresher: WidgetRefresher,
) : ViewModel() {
  val state: StateFlow<Settings> =
    settings.settings.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
      Settings(),
    )

  fun setUnit(unit: TemperatureUnit) = save { settings.setTemperatureUnit(unit) }

  fun setFirstDay(day: DayOfWeek?) = save { settings.setFirstDayOfWeek(day) }

  fun setShowHolidays(show: Boolean) = save { settings.setShowHolidays(show) }

  /* Another source has other permissions: re-read access, re-time its job, and read it now. */
  fun setHealthProvider(provider: HealthProvider) = save {
    settings.setHealthProvider(provider)
    health.recheck()
    scheduler.scheduleAll()
    health.refresh()
  }

  /** Fetches everything now instead of at the next scheduled run. */
  fun refreshNow() = scheduler.refreshNow()

  private fun save(block: suspend () -> Unit) {
    viewModelScope.launch {
      block()
      refresher.refresh()
    }
  }

  private companion object {
    const val STOP_TIMEOUT_MS = 5_000L
  }
}
