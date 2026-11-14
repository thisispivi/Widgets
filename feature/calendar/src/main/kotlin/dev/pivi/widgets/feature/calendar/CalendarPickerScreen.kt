package dev.pivi.widgets.feature.calendar

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pivi.widgets.core.common.RefreshWidgets
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.designsystem.PiviTopBar
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The calendars on the phone and which count; `selected == null` means "every visible one". */
internal data class PickerUiState(
  val calendars: List<CalendarInfo> = emptyList(),
  val selected: Set<Long>? = null,
)

/** Reads the phone's calendars and saves the selection. */
@HiltViewModel
internal class CalendarPickerViewModel
@Inject
constructor(
  private val repository: CalendarRepository,
  private val settings: SettingsRepository,
  private val refreshWidgets: RefreshWidgets,
) : ViewModel() {
  val state: StateFlow<PickerUiState> =
    combine(flow { emit(repository.calendars()) }, settings.settings) { calendars, settings ->
        PickerUiState(calendars, settings.calendarIds)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PickerUiState())

  fun setAllVisible(all: Boolean) {
    val visible = state.value.calendars.filter { it.visible }.mapTo(mutableSetOf()) { it.id }
    save(if (all) null else visible)
  }

  fun toggle(calendar: CalendarInfo) {
    val current = state.value
    val selected =
      current.selected ?: current.calendars.filter { it.visible }.mapTo(mutableSetOf()) { it.id }
    save(if (calendar.id in selected) selected - calendar.id else selected + calendar.id)
  }

  private fun save(ids: Set<Long>?) {
    viewModelScope.launch {
      settings.setCalendarIds(ids)
      repository.invalidate()
      refreshWidgets.refresh()
    }
  }

  private companion object {
    const val STOP_TIMEOUT_MS = 5_000L
  }
}

/** The calendars setting. */
@Composable
public fun CalendarPickerRoute(onBack: () -> Unit) {
  val viewModel: CalendarPickerViewModel = hiltViewModel()
  val state by viewModel.state.collectAsStateWithLifecycle()
  CalendarPickerScreen(state, viewModel::setAllVisible, viewModel::toggle, onBack)
}

/** The phone's calendars with a checkbox each, and "every visible calendar" above them. */
@Composable
internal fun CalendarPickerScreen(
  state: PickerUiState,
  onAllVisible: (Boolean) -> Unit,
  onToggle: (CalendarInfo) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = { PiviTopBar(stringResource(R.string.calendar_picker_title), onBack = onBack) },
  ) { padding ->
    LazyColumn(Modifier.padding(padding)) {
      item {
        ListItem(
          headlineContent = { Text(stringResource(R.string.calendar_picker_all)) },
          trailingContent = {
            Switch(checked = state.selected == null, onCheckedChange = onAllVisible)
          },
        )
      }
      items(state.calendars, key = { it.id }) { calendar ->
        val checked = state.selected?.contains(calendar.id) ?: calendar.visible
        ListItem(
          headlineContent = { Text(calendar.name) },
          supportingContent = { Text(calendar.account) },
          trailingContent = {
            Checkbox(checked = checked, onCheckedChange = { onToggle(calendar) })
          },
        )
      }
    }
  }
}
