package dev.pivi.widgets.widgets.clock

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import dev.pivi.widgets.core.designsystem.LocalWidgetStyle
import dev.pivi.widgets.core.designsystem.WidgetStyle
import dev.pivi.widgets.core.designsystem.WidgetStyleTheme
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.feature.weather.WeatherReport
import dev.pivi.widgets.widgets.ClockWeatherHeader
import dev.pivi.widgets.widgets.WidgetPanel
import dev.pivi.widgets.widgets.currentWidgetStyle
import dev.pivi.widgets.widgets.widgetRepositories
import kotlinx.coroutines.flow.first

/** The date and time with the current weather beside them, at 4x2. */
public class ClockWidget : GlanceAppWidget() {
  override val sizeMode: SizeMode = SizeMode.Responsive(setOf(Wide))

  override val previewSizeMode: SizeMode.Responsive = SizeMode.Responsive(setOf(Wide))

  /* Per-instance state only: this widget's style. */
  override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val repositories = context.widgetRepositories()
    /*
     * Read before the first frame: a tap after the session closed starts a new one, and starting
     * every section from Loading flashed spinners over data that was already stored.
     */
    val stateNow = repositories.weather().state.first()
    provideContent {
      val state by repositories.weather().state.collectAsState(stateNow)
      WidgetStyleTheme(currentWidgetStyle()) { ClockContent(state) }
    }
  }

  /* A single composition without effects, so the data is read up front. */
  override suspend fun providePreview(context: Context, widgetCategory: Int) {
    val state =
      context.widgetRepositories().let { repositories -> repositories.weather().state.first() }
    provideContent { WidgetStyleTheme(WidgetStyle()) { ClockContent(state) } }
  }

  internal companion object {
    /** 4x2 cells. */
    val Wide = DpSize(250.dp, 110.dp)
  }
}

/** The clock and weather header, centered in the panel's height. */
@Composable
internal fun ClockContent(state: SectionState<WeatherReport>) {
  WidgetPanel(verticalAlignment = Alignment.CenterVertically) {
    ClockWeatherHeader(state, LocalWidgetStyle.current)
  }
}
