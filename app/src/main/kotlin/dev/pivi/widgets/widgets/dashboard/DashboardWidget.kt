package dev.pivi.widgets.widgets.dashboard

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.pivi.widgets.R
import dev.pivi.widgets.core.common.firstResolvable
import dev.pivi.widgets.core.common.launchIntentFor
import dev.pivi.widgets.core.designsystem.LocalWidgetStyle
import dev.pivi.widgets.core.designsystem.WidgetPart
import dev.pivi.widgets.core.designsystem.WidgetStyle
import dev.pivi.widgets.core.designsystem.WidgetStyleTheme
import dev.pivi.widgets.core.designsystem.WidgetTheme
import dev.pivi.widgets.core.designsystem.WidgetTokens
import dev.pivi.widgets.core.designsystem.glassBackground
import dev.pivi.widgets.core.designsystem.widgetStyle
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.feature.calendar.CalendarRepository
import dev.pivi.widgets.feature.calendar.CalendarSection
import dev.pivi.widgets.feature.health.HealthRepository
import dev.pivi.widgets.feature.health.HealthSection
import dev.pivi.widgets.feature.health.HealthSummary
import dev.pivi.widgets.feature.smarthome.LightButton
import dev.pivi.widgets.feature.smarthome.LightRepository
import dev.pivi.widgets.feature.smarthome.LightState
import dev.pivi.widgets.feature.weather.WeatherHeader
import dev.pivi.widgets.feature.weather.WeatherReport
import dev.pivi.widgets.feature.weather.WeatherRepository
import kotlinx.coroutines.flow.first

/** The repositories the dashboard reads; Glance code cannot be injected, so it asks Hilt here. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface DashboardEntryPoint {
  fun weather(): WeatherRepository

  fun calendar(): CalendarRepository

  fun health(): HealthRepository

  fun light(): LightRepository
}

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
    val entry = EntryPointAccessors.fromApplication<DashboardEntryPoint>(context)
    provideContent {
      val weather by entry.weather().state.collectAsState(SectionState.Loading)
      val health by entry.health().state.collectAsState(SectionState.Loading)
      val light by entry.light().state.collectAsState(SectionState.Loading)
      WidgetStyleTheme(currentState<Preferences>().widgetStyle()) {
        DashboardContent(DashboardState(weather, health, light)) {
          CalendarSection(entry.calendar(), it)
        }
      }
    }
  }

  /* A single composition without effects, so the data is read up front. */
  override suspend fun providePreview(context: Context, widgetCategory: Int) {
    val entry = EntryPointAccessors.fromApplication<DashboardEntryPoint>(context)
    val state =
      DashboardState(
        entry.weather().state.first(),
        entry.health().state.first(),
        entry.light().state.first(),
      )
    val calendar = entry.calendar().month(0).first()
    provideContent { GlanceTheme { DashboardContent(state) { CalendarSection(calendar, it) } } }
  }

  internal companion object {
    /** 4x5 cells: no tomorrow row, five hourly slots. */
    val Small = DpSize(250.dp, 320.dp)

    /** 6x5 cells: no tomorrow row. */
    val Medium = DpSize(350.dp, 320.dp)

    /** 6x6 cells: everything. */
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
  Column(
    modifier = GlanceModifier.fillMaxSize().appWidgetBackground().glassBackground().padding(14.dp)
  ) {
    if (header) Header(state, style)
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
private fun Header(state: DashboardState, style: WidgetStyle) {
  Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
    if (style.shows(WidgetPart.Clock)) Clock(style)
    /* Weighted, not wrapped: a wrapped column takes the temperature's width and clips the line below. */
    if (style.shows(WidgetPart.Weather)) {
      Column(modifier = GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.End) {
        WeatherHeader(state.weather)
      }
    }
  }
}

/*
 * TextClock is a RemoteViews view, outside Glance's text styles, so the style reaches it through
 * the RemoteViews setters. Its font stays the system one: RemoteViews cannot change a typeface.
 */
@Composable
private fun Clock(style: WidgetStyle) {
  val context = LocalContext.current
  val description = context.getString(R.string.dashboard_open_clock)
  val scale = style.textScale / PERCENT
  val views =
    RemoteViews(context.packageName, R.layout.widget_clock).apply {
      setTextViewTextSize(R.id.clock_date, TypedValue.COMPLEX_UNIT_SP, CLOCK_DATE_SP * scale)
      setTextViewTextSize(R.id.clock_time, TypedValue.COMPLEX_UNIT_SP, CLOCK_TIME_SP * scale)
    }
  /* A forced theme picks one side of the day and night colors the layout's resources follow. */
  if (style.theme != WidgetTheme.System) {
    val colors = GlanceTheme.colors
    views.setTextColor(R.id.clock_date, colors.onSurfaceVariant.getColor(context).toArgb())
    views.setTextColor(R.id.clock_time, colors.onSurface.getColor(context).toArgb())
  }
  Box(
    modifier =
      GlanceModifier.clickable(actionStartActivity(clockIntent(context))).semantics {
        contentDescription = description
      }
  ) {
    AndroidRemoteViews(views)
  }
}

private const val PERCENT = 100f

/* The sizes in widget_clock.xml, which the style scales. */
private const val CLOCK_DATE_SP = 16f
private const val CLOCK_TIME_SP = 52f

@Composable
private fun ColumnScope.Gap() {
  Spacer(GlanceModifier.height(WidgetTokens.gap))
}

/* Samsung Clock answers ACTION_SHOW_ALARMS; its launcher intent covers a build that does not. */
private fun clockIntent(context: Context): Intent =
  (context.firstResolvable(
      Intent(AlarmClock.ACTION_SHOW_ALARMS),
      context.launchIntentFor(SAMSUNG_CLOCK),
    ) ?: Intent(AlarmClock.ACTION_SHOW_ALARMS))
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

private const val SAMSUNG_CLOCK = "com.sec.android.app.clockpackage"
