package dev.pivi.widgets.widgets.dashboard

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
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import dev.pivi.widgets.core.designsystem.LocalWidgetStyle
import dev.pivi.widgets.core.designsystem.WidgetPart
import dev.pivi.widgets.core.designsystem.WidgetStyle
import dev.pivi.widgets.core.designsystem.WidgetStyleTheme
import dev.pivi.widgets.core.designsystem.WidgetTokens
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.feature.calendar.CalendarSection
import dev.pivi.widgets.feature.health.HealthSection
import dev.pivi.widgets.feature.health.HealthSummary
import dev.pivi.widgets.feature.smarthome.LightButton
import dev.pivi.widgets.feature.smarthome.LightState
import dev.pivi.widgets.feature.weather.WeatherReport
import dev.pivi.widgets.widgets.ClockWeatherHeader
import dev.pivi.widgets.widgets.WidgetPanel
import dev.pivi.widgets.widgets.currentWidgetStyle
import dev.pivi.widgets.widgets.widgetRepositories
import kotlinx.coroutines.flow.first

/** Every section's state at one moment. */
internal data class DashboardState(
  val weather: SectionState<WeatherReport> = SectionState.Loading,
  val health: SectionState<HealthSummary> = SectionState.Loading,
  val light: SectionState<LightState> = SectionState.Loading,
)

/**
 * The 6x6 dashboard: a header with the clock and the current weather, a row with today's health and
 * the light, then the month grid with event titles. Each part is a feature's section; this file
 * only lays them out.
 */
public class DashboardWidget : GlanceAppWidget() {
  override val sizeMode: SizeMode = SizeMode.Responsive(setOf(Small, Medium, Large))

  override val previewSizeMode: SizeMode.Responsive = SizeMode.Responsive(setOf(Large))

  /* Per-instance state only: the calendar's month offset and this widget's style. */
  override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val repositories = context.widgetRepositories()
    /*
     * Read before the first frame: a tap after the session closed starts a new one, and starting
     * every section from Loading flashed spinners over data that was already stored.
     */
    val weatherNow = repositories.weather().state.first()
    val healthNow = repositories.health().state.first()
    val lightNow = repositories.light().state.first()
    provideContent {
      val weather by repositories.weather().state.collectAsState(weatherNow)
      val health by repositories.health().state.collectAsState(healthNow)
      val light by repositories.light().state.collectAsState(lightNow)
      WidgetStyleTheme(currentWidgetStyle()) {
        DashboardContent(DashboardState(weather, health, light)) {
          CalendarSection(repositories.calendar(), it)
        }
      }
    }
  }

  /* A single composition without effects, so the data is read up front. */
  override suspend fun providePreview(context: Context, widgetCategory: Int) {
    val repositories = context.widgetRepositories()
    val state =
      DashboardState(
        repositories.weather().state.first(),
        repositories.health().state.first(),
        repositories.light().state.first(),
      )
    val calendar = repositories.calendar().month(0).first()
    provideContent {
      WidgetStyleTheme(WidgetStyle()) {
        DashboardContent(state) { CalendarSection(calendar, it) }
      }
    }
  }

  internal companion object {
    /** 4x5 cells, the smallest the dashboard resizes to. */
    val Small = DpSize(250.dp, 320.dp)

    /** 6x5 cells. */
    val Medium = DpSize(350.dp, 320.dp)

    /** 6x6 cells, the size it is placed at. */
    val Large = DpSize(350.dp, 420.dp)
  }
}

/**
 * The dashboard layout; the month grid takes whatever height the other parts leave. Parts the
 * widget's style leaves out are skipped, and the rows close up around them.
 */
@Composable
internal fun DashboardContent(
  state: DashboardState,
  calendar: @Composable (GlanceModifier) -> Unit,
) {
  val style = LocalWidgetStyle.current
  val header = style.shows(WidgetPart.Clock) || style.shows(WidgetPart.Weather)
  val middle = style.shows(WidgetPart.Health) || style.shows(WidgetPart.Light)
  WidgetPanel {
    if (header) ClockWeatherHeader(state.weather, style)
    if (header && middle) Gap()
    /* Health and the light share one row up top, so the month grid gets the rest of the height. */
    if (middle) {
      Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (style.shows(WidgetPart.Health)) {
          HealthSection(state.health, GlanceModifier.defaultWeight())
        } else {
          Spacer(GlanceModifier.defaultWeight())
        }
        if (style.shows(WidgetPart.Light)) {
          Spacer(GlanceModifier.width(WidgetTokens.gap))
          LightButton(state.light)
        }
      }
    }
    if (style.shows(WidgetPart.Calendar)) {
      if (header || middle) Gap()
      calendar(GlanceModifier.fillMaxWidth().defaultWeight())
    }
  }
}

@Composable
private fun ColumnScope.Gap() {
  Spacer(GlanceModifier.height(WidgetTokens.gap))
}
