package dev.pivi.widgets.widgets.configure

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.core.designsystem.WidgetPart
import dev.pivi.widgets.core.designsystem.WidgetStyle
import dev.pivi.widgets.core.designsystem.setWidgetStyle
import dev.pivi.widgets.core.designsystem.widgetStyle
import dev.pivi.widgets.widgets.WidgetRefresher
import dev.pivi.widgets.widgets.calendar.CalendarReceiver
import dev.pivi.widgets.widgets.clock.ClockReceiver
import dev.pivi.widgets.widgets.dashboard.DashboardReceiver
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * One placed widget's style while it is edited.
 *
 * @property style `null` until the stored style is read.
 * @property parts the parts this kind of widget can leave out, so the screen only offers those.
 * @property eventsPerDay this kind of widget draws the month grid, so the lines per day matter.
 */
internal data class ConfigureUiState(
  val style: WidgetStyle? = null,
  val parts: List<WidgetPart> = emptyList(),
  val eventsPerDay: Boolean = false,
)

/**
 * Reads the style of the widget the launcher passed in and saves it back to that widget's Glance
 * state, so each placed widget keeps its own look.
 */
@HiltViewModel
internal class WidgetConfigureViewModel
@Inject
constructor(
  @param:ApplicationContext private val context: Context,
  savedState: SavedStateHandle,
  private val refresher: WidgetRefresher,
) : ViewModel() {
  private val appWidgetId: Int =
    savedState[AppWidgetManager.EXTRA_APPWIDGET_ID] ?: AppWidgetManager.INVALID_APPWIDGET_ID

  private val mutableState = MutableStateFlow(optionsOf(appWidgetId))

  val state: StateFlow<ConfigureUiState> = mutableState.asStateFlow()

  init {
    viewModelScope.launch {
      val stored =
        getAppWidgetState<Preferences>(context, PreferencesGlanceStateDefinition, glanceId())
      mutableState.value = mutableState.value.copy(style = stored.widgetStyle())
    }
  }

  fun update(style: WidgetStyle) {
    mutableState.value = mutableState.value.copy(style = style)
  }

  /** Stores the style, redraws, then calls [onSaved] so the screen can close. */
  fun save(onSaved: () -> Unit) {
    val style = mutableState.value.style ?: return
    viewModelScope.launch {
      updateAppWidgetState(context, glanceId()) { it.setWidgetStyle(style) }
      refresher.refresh()
      onSaved()
    }
  }

  private fun glanceId() = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)

  /* What each kind of widget can change beyond the look every widget shares. */
  private fun optionsOf(id: Int): ConfigureUiState =
    when (AppWidgetManager.getInstance(context).getAppWidgetInfo(id)?.provider?.className) {
      DashboardReceiver::class.java.name ->
        ConfigureUiState(parts = WidgetPart.entries, eventsPerDay = true)
      ClockReceiver::class.java.name ->
        ConfigureUiState(parts = listOf(WidgetPart.Clock, WidgetPart.Weather))
      CalendarReceiver::class.java.name -> ConfigureUiState(eventsPerDay = true)
      else -> ConfigureUiState()
    }
}
