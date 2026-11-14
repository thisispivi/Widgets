package dev.pivi.widgets.widgets.light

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
import dev.pivi.widgets.core.designsystem.WidgetStyle
import dev.pivi.widgets.core.designsystem.WidgetStyleTheme
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.feature.smarthome.LightButton
import dev.pivi.widgets.feature.smarthome.LightState
import dev.pivi.widgets.widgets.WidgetPanel
import dev.pivi.widgets.widgets.currentWidgetStyle
import dev.pivi.widgets.widgets.widgetRepositories
import kotlinx.coroutines.flow.first

/** The light switch on its own, in one cell. */
public class LightWidget : GlanceAppWidget() {
  override val sizeMode: SizeMode = SizeMode.Responsive(setOf(Cell))

  override val previewSizeMode: SizeMode.Responsive = SizeMode.Responsive(setOf(Cell))

  /* Per-instance state only: this widget's style. */
  override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val repositories = context.widgetRepositories()
    /*
     * Read before the first frame: a tap after the session closed starts a new one, and starting
     * every section from Loading flashed spinners over data that was already stored.
     */
    val stateNow = repositories.light().state.first()
    provideContent {
      val state by repositories.light().state.collectAsState(stateNow)
      WidgetStyleTheme(currentWidgetStyle()) { LightContent(state) }
    }
  }

  /* A single composition without effects, so the data is read up front. */
  override suspend fun providePreview(context: Context, widgetCategory: Int) {
    val state =
      context.widgetRepositories().let { repositories -> repositories.light().state.first() }
    provideContent { WidgetStyleTheme(WidgetStyle()) { LightContent(state) } }
  }

  internal companion object {
    /** 1x1 cell. */
    val Cell = DpSize(50.dp, 50.dp)
  }
}

/** The switch centered on the panel. */
@Composable
internal fun LightContent(state: SectionState<LightState>) {
  WidgetPanel(
    padding = 2.dp,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    LightButton(state)
  }
}
