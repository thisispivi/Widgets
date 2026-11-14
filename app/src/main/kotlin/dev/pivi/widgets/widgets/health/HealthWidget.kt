package dev.pivi.widgets.widgets.health

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.fillMaxWidth
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import dev.pivi.widgets.core.designsystem.WidgetStyle
import dev.pivi.widgets.core.designsystem.WidgetStyleTheme
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.feature.health.HealthSection
import dev.pivi.widgets.feature.health.HealthSummary
import dev.pivi.widgets.widgets.WidgetPanel
import dev.pivi.widgets.widgets.currentWidgetStyle
import dev.pivi.widgets.widgets.widgetRepositories
import kotlinx.coroutines.flow.first

/** Today's steps, active time and active calories on one 4x1 row. */
public class HealthWidget : GlanceAppWidget() {
  override val sizeMode: SizeMode = SizeMode.Responsive(setOf(Strip))

  override val previewSizeMode: SizeMode.Responsive = SizeMode.Responsive(setOf(Strip))

  /* Per-instance state only: this widget's style. */
  override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val repositories = context.widgetRepositories()
    /*
     * Read before the first frame: a tap after the session closed starts a new one, and starting
     * every section from Loading flashed spinners over data that was already stored.
     */
    val stateNow = repositories.health().state.first()
    provideContent {
      val state by repositories.health().state.collectAsState(stateNow)
      WidgetStyleTheme(currentWidgetStyle()) { HealthContent(state) }
    }
  }

  /* A single composition without effects, so the data is read up front. */
  override suspend fun providePreview(context: Context, widgetCategory: Int) {
    val state =
      context.widgetRepositories().let { repositories -> repositories.health().state.first() }
    provideContent { WidgetStyleTheme(WidgetStyle()) { HealthContent(state) } }
  }

  internal companion object {
    /** 4x1 cells. */
    val Strip = DpSize(250.dp, 50.dp)
  }
}

/** Today's totals filling the panel. */
@Composable
internal fun HealthContent(state: SectionState<HealthSummary>) {
  WidgetPanel(padding = 6.dp, verticalAlignment = Alignment.CenterVertically) {
    HealthSection(state, GlanceModifier.fillMaxWidth())
  }
}
