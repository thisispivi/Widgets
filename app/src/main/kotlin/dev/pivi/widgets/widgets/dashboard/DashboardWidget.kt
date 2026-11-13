package dev.pivi.widgets.widgets.dashboard

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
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
import dev.pivi.widgets.core.designsystem.WidgetTokens
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.feature.alarms.AlarmRepository
import dev.pivi.widgets.feature.alarms.AlarmSlot
import dev.pivi.widgets.feature.alarms.AlarmsSection
import dev.pivi.widgets.feature.calendar.CalendarRepository
import dev.pivi.widgets.feature.calendar.CalendarSection
import dev.pivi.widgets.feature.health.HealthRepository
import dev.pivi.widgets.feature.health.HealthSection
import dev.pivi.widgets.feature.health.HealthSummary
import dev.pivi.widgets.feature.smarthome.LightButton
import dev.pivi.widgets.feature.smarthome.LightRepository
import dev.pivi.widgets.feature.smarthome.LightState
import dev.pivi.widgets.feature.weather.HOURLY_SLOTS
import dev.pivi.widgets.feature.weather.HOURLY_SLOTS_NARROW
import dev.pivi.widgets.feature.weather.HourlyStrip
import dev.pivi.widgets.feature.weather.TomorrowRow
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

  fun alarms(): AlarmRepository

  fun health(): HealthRepository

  fun light(): LightRepository
}

/** Every section's state at one moment. */
internal data class DashboardState(
  val weather: SectionState<WeatherReport> = SectionState.Loading,
  val alarms: SectionState<List<AlarmSlot>> = SectionState.Loading,
  val health: SectionState<HealthSummary> = SectionState.Loading,
  val light: SectionState<LightState> = SectionState.Loading,
)

/**
 * The 6x6 dashboard: header, hourly strip, tomorrow, month grid, and a footer with alarms and
 * health. Each part is a feature's section; this file only lays them out and drops parts as the
 * widget shrinks.
 */
public class DashboardWidget : GlanceAppWidget() {
  override val sizeMode: SizeMode = SizeMode.Responsive(setOf(Small, Medium, Large))

  override val previewSizeMode: SizeMode.Responsive = SizeMode.Responsive(setOf(Large))

  /* Per-instance UI state only: the calendar's month offset. */
  override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val entry = EntryPointAccessors.fromApplication<DashboardEntryPoint>(context)
    provideContent {
      val weather by entry.weather().state.collectAsState(SectionState.Loading)
      val alarms by entry.alarms().widgetState.collectAsState(SectionState.Loading)
      val health by entry.health().state.collectAsState(SectionState.Loading)
      val light by entry.light().state.collectAsState(SectionState.Loading)
      GlanceTheme {
        DashboardContent(DashboardState(weather, alarms, health, light)) {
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
        entry.alarms().widgetState.first(),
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
 * The dashboard layout for the current [LocalSize]. Below 6x6 the tomorrow row goes first, then the
 * hourly strip shrinks to five slots on the narrow layout.
 */
@Composable
internal fun DashboardContent(
  state: DashboardState,
  calendar: @Composable (GlanceModifier) -> Unit,
) {
  val size = LocalSize.current
  val tall = size.height >= DashboardWidget.Large.height
  val wide = size.width >= DashboardWidget.Medium.width
  Column(
    modifier =
      GlanceModifier.fillMaxSize()
        .appWidgetBackground()
        .background(GlanceTheme.colors.widgetBackground)
        .cornerRadius(android.R.dimen.system_app_widget_background_radius)
        .padding(12.dp)
  ) {
    Header(state)
    Gap()
    HourlyStrip(
      state.weather,
      if (wide) HOURLY_SLOTS else HOURLY_SLOTS_NARROW,
      GlanceModifier.fillMaxWidth(),
    )
    if (tall) {
      Gap()
      TomorrowRow(state.weather, GlanceModifier.fillMaxWidth())
    }
    Gap()
    calendar(GlanceModifier.fillMaxWidth().defaultWeight())
    Gap()
    Footer(state)
  }
}

@Composable
private fun Header(state: DashboardState) {
  Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
    Clock()
    Spacer(GlanceModifier.defaultWeight())
    Column(horizontalAlignment = Alignment.End) {
      WeatherHeader(state.weather)
      Gap()
      LightButton(state.light)
    }
  }
}

@Composable
private fun Footer(state: DashboardState) {
  Row(modifier = GlanceModifier.fillMaxWidth()) {
    AlarmsSection(state.alarms, GlanceModifier.defaultWeight())
    Spacer(GlanceModifier.width(WidgetTokens.gap))
    HealthSection(state.health, GlanceModifier.defaultWeight())
  }
}

@Composable
private fun Clock() {
  val context = LocalContext.current
  val description = context.getString(R.string.dashboard_open_clock)
  Box(
    modifier =
      GlanceModifier.clickable(actionStartActivity(clockIntent(context))).semantics {
        contentDescription = description
      }
  ) {
    AndroidRemoteViews(RemoteViews(context.packageName, R.layout.widget_clock))
  }
}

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
