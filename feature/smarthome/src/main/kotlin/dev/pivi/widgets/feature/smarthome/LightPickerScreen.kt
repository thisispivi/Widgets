package dev.pivi.widgets.feature.smarthome

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pivi.widgets.core.common.RefreshWidgets
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.designsystem.PiviTopBar
import dev.pivi.widgets.core.model.LightDevice
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The on/off devices in the home and the one chosen; `failed` when the list could not load. */
internal data class LightPickerState(
  val devices: List<LightDevice> = emptyList(),
  val chosen: String? = null,
  val failed: Boolean = false,
)

/** Lists the home's on/off devices and saves the chosen one. */
@HiltViewModel
internal class LightPickerViewModel
@Inject
constructor(
  private val repository: LightRepository,
  private val refreshWidgets: RefreshWidgets,
  settings: SettingsRepository,
) : ViewModel() {
  val state: StateFlow<LightPickerState> =
    combine(flow { emit(repository.devices()) }, settings.settings) { devices, settings ->
        LightPickerState(devices.getOrDefault(emptyList()), settings.light?.id, devices.isFailure)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LightPickerState())

  fun choose(device: LightDevice, onDone: () -> Unit) {
    viewModelScope.launch {
      repository.choose(device)
      refreshWidgets.refresh()
      onDone()
    }
  }

  private companion object {
    const val STOP_TIMEOUT_MS = 5_000L
  }
}

/** The light setting. */
@Composable
public fun LightPickerRoute(onBack: () -> Unit) {
  val viewModel: LightPickerViewModel = hiltViewModel()
  val state by viewModel.state.collectAsStateWithLifecycle()
  Scaffold(
    modifier = Modifier.fillMaxSize(),
    topBar = { PiviTopBar(stringResource(R.string.light_picker_title), onBack = onBack) },
  ) { padding ->
    LazyColumn(Modifier.padding(padding)) {
      item {
        Text(
          stringResource(
            if (state.failed) R.string.light_picker_failed else R.string.light_picker_hint
          ),
          modifier = Modifier.padding(16.dp),
        )
      }
      items(state.devices, key = { it.id }) { device ->
        ListItem(
          headlineContent = { Text(device.name) },
          leadingContent = {
            RadioButton(
              selected = device.id == state.chosen,
              onClick = { viewModel.choose(device, onBack) },
            )
          },
          modifier = Modifier.clickable { viewModel.choose(device, onBack) },
        )
      }
    }
  }
}
