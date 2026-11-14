package dev.pivi.widgets.widgets.calendar

import android.content.Context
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
import dev.pivi.widgets.feature.calendar.CalendarSection
import dev.pivi.widgets.widgets.WidgetPanel
import dev.pivi.widgets.widgets.currentWidgetStyle
import dev.pivi.widgets.widgets.widgetRepositories
import kotlinx.coroutines.flow.first

/** The month grid on its own, with paging and each day's events, from 4x4. */
public class CalendarWidget : GlanceAppWidget() {
  override val sizeMode: SizeMode = SizeMode.Responsive(setOf(Square, Large))

  override val previewSizeMode: SizeMode.Responsive = SizeMode.Responsive(setOf(Square))

  /* Per-instance state only: the month offset and this widget's style. */
  override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val calendar = context.widgetRepositories().calendar()
    provideContent {
      WidgetStyleTheme(currentWidgetStyle()) {
        WidgetPanel(padding = 8.dp) { CalendarSection(calendar, GlanceModifier.fillMaxSize()) }
      }
    }
  }

  /* A single composition without effects, so the month is read up front. */
  override suspend fun providePreview(context: Context, widgetCategory: Int) {
    val month = context.widgetRepositories().calendar().month(0).first()
    provideContent {
      WidgetStyleTheme(WidgetStyle()) {
        WidgetPanel(padding = 8.dp) { CalendarSection(month, GlanceModifier.fillMaxSize()) }
      }
    }
  }

  internal companion object {
    /** 4x4 cells. */
    val Square = DpSize(250.dp, 250.dp)

    /** 5x5 cells and up: more lines per day fit. */
    val Large = DpSize(300.dp, 360.dp)
  }
}
