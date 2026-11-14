package dev.pivi.widgets.widgets.weather

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import dev.pivi.widgets.core.designsystem.WidgetStyle
import dev.pivi.widgets.core.designsystem.WidgetStyleTheme
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.feature.weather.WeatherCompact
import dev.pivi.widgets.feature.weather.WeatherHeader
import dev.pivi.widgets.feature.weather.WeatherReport
import dev.pivi.widgets.widgets.WidgetPanel
import dev.pivi.widgets.widgets.currentWidgetStyle
import dev.pivi.widgets.widgets.widgetRepositories
import kotlinx.coroutines.flow.first

/**
 * The current weather on its own: icon, temperature, place and chance of rain at 2x2, the full
 * header with today's range from 4x2.
 */
public class WeatherWidget : GlanceAppWidget() {
  override val sizeMode: SizeMode = SizeMode.Responsive(setOf(Compact, Wide))

  override val previewSizeMode: SizeMode.Responsive = SizeMode.Responsive(setOf(Compact))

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
      WidgetStyleTheme(currentWidgetStyle()) { WeatherContent(state) }
    }
  }

  /* A single composition without effects, so the data is read up front. */
  override suspend fun providePreview(context: Context, widgetCategory: Int) {
    val state =
      context.widgetRepositories().let { repositories -> repositories.weather().state.first() }
    provideContent { WidgetStyleTheme(WidgetStyle()) { WeatherContent(state) } }
  }

  internal companion object {
    /** 2x2 cells. */
    val Compact = DpSize(110.dp, 110.dp)

    /** 4x2 cells and wider: room for the range and the place beside the temperature. */
    val Wide = DpSize(250.dp, 110.dp)
  }
}

/** The weather in the space it has. */
@Composable
internal fun WeatherContent(state: SectionState<WeatherReport>) {
  WidgetPanel(
    padding = 12.dp,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (LocalSize.current.width >= WeatherWidget.Wide.width) {
      WeatherHeader(state, GlanceModifier.fillMaxWidth())
    } else {
      WeatherCompact(state, GlanceModifier.fillMaxSize())
    }
  }
}
