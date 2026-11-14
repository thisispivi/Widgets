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
 * @property parts the parts this kind of widget has, so the screen only offers those.
 */
internal data class ConfigureUiState(
  val style: WidgetStyle? = null,
  val parts: List<WidgetPart> = emptyList(),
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

  private val mutableState = MutableStateFlow(ConfigureUiState(parts = partsOf(appWidgetId)))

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

  /* Only the dashboard has parts to leave out; the others ignore the setting. */
  private fun partsOf(id: Int): List<WidgetPart> {
    val provider = AppWidgetManager.getInstance(context).getAppWidgetInfo(id)?.provider
    return if (provider?.className == DashboardReceiver::class.java.name) WidgetPart.entries
    else emptyList()
  }
}
