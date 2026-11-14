package dev.pivi.widgets.widgets.agenda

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
import androidx.glance.layout.fillMaxSize
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import dev.pivi.widgets.core.designsystem.WidgetStyle
import dev.pivi.widgets.core.designsystem.WidgetStyleTheme
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.feature.calendar.Agenda
import dev.pivi.widgets.feature.calendar.AgendaSection
import dev.pivi.widgets.widgets.WidgetPanel
import dev.pivi.widgets.widgets.currentWidgetStyle
import dev.pivi.widgets.widgets.widgetRepositories
import kotlinx.coroutines.flow.first

/** The coming week's events as a list, day by day, from 4x2. */
public class AgendaWidget : GlanceAppWidget() {
  override val sizeMode: SizeMode = SizeMode.Responsive(setOf(Short, Tall))

  override val previewSizeMode: SizeMode.Responsive = SizeMode.Responsive(setOf(Tall))

  /* Per-instance state only: this widget's style. */
  override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val repositories = context.widgetRepositories()
    /*
     * Read before the first frame: a tap after the session closed starts a new one, and starting
     * every section from Loading flashed spinners over data that was already stored.
     */
    val stateNow = repositories.calendar().agenda().first()
    provideContent {
      val state by repositories.calendar().agenda().collectAsState(stateNow)
      WidgetStyleTheme(currentWidgetStyle()) { AgendaContent(state) }
    }
  }

  /* A single composition without effects, so the data is read up front. */
  override suspend fun providePreview(context: Context, widgetCategory: Int) {
    val state =
      context.widgetRepositories().let { repositories -> repositories.calendar().agenda().first() }
    provideContent { WidgetStyleTheme(WidgetStyle()) { AgendaContent(state) } }
  }

  internal companion object {
    /** 4x2 cells. */
    val Short = DpSize(250.dp, 110.dp)

    /** 4x3 cells and taller. */
    val Tall = DpSize(250.dp, 180.dp)
  }
}

/** The agenda filling the panel. */
@Composable
internal fun AgendaContent(state: SectionState<Agenda>) {
  WidgetPanel(padding = 10.dp) { AgendaSection(state, GlanceModifier.fillMaxSize()) }
}
