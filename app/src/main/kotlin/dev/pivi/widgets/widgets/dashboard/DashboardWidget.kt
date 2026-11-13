package dev.pivi.widgets.widgets.dashboard

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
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
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import dev.pivi.widgets.R
import dev.pivi.widgets.core.common.firstResolvable
import dev.pivi.widgets.core.common.launchIntentFor
import dev.pivi.widgets.core.designsystem.NeedsSetup
import dev.pivi.widgets.core.designsystem.WidgetTokens
import dev.pivi.widgets.core.model.Section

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
    provideContent { GlanceTheme { DashboardContent() } }
  }

  override suspend fun providePreview(context: Context, widgetCategory: Int) {
    provideContent { GlanceTheme { DashboardContent() } }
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

/** The dashboard layout for the current [LocalSize]. */
@Composable
internal fun DashboardContent() {
  val size = LocalSize.current
  val tall = size.height >= DashboardWidget.Large.height
  Column(
    modifier =
      GlanceModifier.fillMaxSize()
        .appWidgetBackground()
        .background(GlanceTheme.colors.widgetBackground)
        .cornerRadius(android.R.dimen.system_app_widget_background_radius)
        .padding(12.dp)
  ) {
    Header()
    Gap()
    NeedsSetup(Section.Weather, GlanceModifier.fillMaxWidth())
    if (tall) {
      Gap()
      NeedsSetup(Section.Weather, GlanceModifier.fillMaxWidth())
    }
    Gap()
    NeedsSetup(Section.Calendar, GlanceModifier.fillMaxWidth().defaultWeight())
    Gap()
    Row(modifier = GlanceModifier.fillMaxWidth()) {
      NeedsSetup(Section.Alarms, GlanceModifier.defaultWeight())
      Spacer(GlanceModifier.padding(start = WidgetTokens.gap))
      NeedsSetup(Section.Health, GlanceModifier.defaultWeight())
    }
  }
}

@Composable
private fun Header() {
  Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
    Clock()
    Spacer(GlanceModifier.defaultWeight())
    Column(horizontalAlignment = Alignment.End) {
      NeedsSetup(Section.Weather)
      Gap()
      NeedsSetup(Section.Light)
    }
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
private fun Gap() {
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
