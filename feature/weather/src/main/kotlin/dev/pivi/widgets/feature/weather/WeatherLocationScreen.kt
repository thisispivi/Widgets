package dev.pivi.widgets.feature.weather

import android.Manifest
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.core.common.RefreshWidgets
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.designsystem.PiviTopBar
import dev.pivi.widgets.core.model.WeatherLocation
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

/** What the location screen shows. */
internal data class LocationUiState(
  val current: WeatherLocation? = null,
  val following: Boolean = false,
  val query: String = "",
  val results: List<Pair<String, WeatherLocation>> = emptyList(),
  val searchFailed: Boolean = false,
  val locating: Boolean = false,
  val locationFailed: Boolean = false,
)

/** Searches Open-Meteo as the owner types and saves the picked place. */
@HiltViewModel
internal class WeatherLocationViewModel
@Inject
constructor(
  @param:ApplicationContext private val context: Context,
  private val repository: WeatherRepository,
  private val refreshWidgets: RefreshWidgets,
  settings: SettingsRepository,
) : ViewModel() {
  private val query = MutableStateFlow("")

  /* `true` while locating, `null` once an attempt found nothing. */
  private val locating = MutableStateFlow<Boolean?>(false)

  @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
  private val results =
    query.debounce(SEARCH_DEBOUNCE_MS).transformLatest { text ->
      if (text.length < 2) emit(Result.success(emptyList())) else emit(repository.search(text))
    }

  val state: StateFlow<LocationUiState> =
    combine(settings.settings, query, results, locating) { settings, query, results, locating ->
        LocationUiState(
          current = settings.location,
          following = settings.followLocation,
          query = query,
          results = results.getOrDefault(emptyList()),
          searchFailed = results.isFailure,
          locating = locating == true,
          locationFailed = locating == null,
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LocationUiState())

  fun onQueryChange(text: String) {
    query.value = text
  }

  fun choose(location: WeatherLocation, onDone: () -> Unit) {
    viewModelScope.launch {
      repository.choose(location)
      refreshWidgets.refresh()
      onDone()
    }
  }

  fun useCurrentLocation(onDone: () -> Unit) {
    viewModelScope.launch {
      locating.value = true
      val location = currentLocation(context)
      locating.value = if (location == null) null else false
      if (location != null) {
        repository.follow(location)
        refreshWidgets.refresh()
        onDone()
      }
    }
  }

  fun locationDenied() {
    locating.value = null
  }

  private companion object {
    const val SEARCH_DEBOUNCE_MS = 300L
    const val STOP_TIMEOUT_MS = 5_000L
  }
}

/** The weather location setting: search by name, or use the phone's location once. */
@Composable
public fun WeatherLocationRoute(onBack: () -> Unit) {
  val viewModel: WeatherLocationViewModel = hiltViewModel()
  val state by viewModel.state.collectAsStateWithLifecycle()
  /*
   * Following the phone needs the location from the hourly background refresh: after the
   * foreground grant, Android sends the owner to settings for "Allow all the time". Without it the
   * place still updates whenever the app is open.
   */
  val background =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      viewModel.useCurrentLocation(onBack)
    }
  val permission =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) background.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
      else viewModel.locationDenied()
    }
  WeatherLocationScreen(
    state = state,
    onQueryChange = viewModel::onQueryChange,
    onChoose = { viewModel.choose(it, onBack) },
    onUseCurrentLocation = { permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
    onBack = onBack,
  )
}

/** The place search, its results and "follow my location", for an already-collected [state]. */
@Composable
internal fun WeatherLocationScreen(
  state: LocationUiState,
  onQueryChange: (String) -> Unit,
  onChoose: (WeatherLocation) -> Unit,
  onUseCurrentLocation: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = { PiviTopBar(stringResource(R.string.weather_location_title), onBack = onBack) },
  ) { padding ->
    Column(Modifier.padding(padding).padding(16.dp)) {
      state.current?.let {
        Text(
          stringResource(
            if (state.following) R.string.weather_location_following
            else R.string.weather_location_current,
            it.name,
          )
        )
      }
      OutlinedTextField(
        value = state.query,
        onValueChange = onQueryChange,
        label = { Text(stringResource(R.string.weather_location_search)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
      )
      OutlinedButton(
        onClick = onUseCurrentLocation,
        enabled = !state.locating,
        modifier = Modifier.padding(top = 8.dp),
      ) {
        Text(
          stringResource(
            if (state.locating) R.string.weather_location_locating
            else R.string.weather_location_use_current
          )
        )
      }
      if (state.locationFailed) {
        Text(
          stringResource(R.string.weather_location_failed),
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.padding(top = 8.dp),
        )
      }
      if (state.searchFailed) {
        Text(stringResource(R.string.weather_error), modifier = Modifier.padding(top = 8.dp))
      }
      LazyColumn {
        items(state.results) { (label, location) ->
          ListItem(
            headlineContent = { Text(label) },
            modifier = Modifier.clickable { onChoose(location) },
          )
        }
      }
    }
  }
}
