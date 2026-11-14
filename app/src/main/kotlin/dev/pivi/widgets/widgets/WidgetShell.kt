package dev.pivi.widgets.widgets

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import dev.pivi.widgets.R
import dev.pivi.widgets.core.common.firstResolvable
import dev.pivi.widgets.core.common.launchIntentFor
import dev.pivi.widgets.core.designsystem.WidgetPart
import dev.pivi.widgets.core.designsystem.WidgetStyle
import dev.pivi.widgets.core.designsystem.WidgetTheme
import dev.pivi.widgets.core.designsystem.glassBackground
import dev.pivi.widgets.core.designsystem.widgetStyle
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.feature.weather.WeatherHeader
import dev.pivi.widgets.feature.weather.WeatherReport

/* What every widget shares: its style, its panel, and the clock with the weather. */

/** The style the owner set for the widget being composed; the default when none was set. */
@Composable
internal fun currentWidgetStyle(): WidgetStyle = currentState<Preferences>().widgetStyle()

/** The glass panel a widget's content sits on, in the style around it. */
@Composable
internal fun WidgetPanel(
  modifier: GlanceModifier = GlanceModifier,
  padding: Dp = 14.dp,
  horizontalAlignment: Alignment.Horizontal = Alignment.Start,
  verticalAlignment: Alignment.Vertical = Alignment.Top,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier = modifier.fillMaxSize().appWidgetBackground().glassBackground().padding(padding),
    horizontalAlignment = horizontalAlignment,
    verticalAlignment = verticalAlignment,
    content = content,
  )
}

/*
 * The date and a ticking clock. TextClock ticks inside the launcher, so the widget never wakes the
 * app for the time. It is a RemoteViews view, outside Glance's text styles, so the style reaches
 * it through the RemoteViews setters; its font stays the system one, as RemoteViews cannot change
 * a typeface.
 */
/** The date over the time; tapping opens the clock app. */
@Composable
internal fun WidgetClock(style: WidgetStyle) {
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

/**
 * The clock on the left and the current weather on the right: the dashboard and clock widget
 * header.
 */
@Composable
internal fun ClockWeatherHeader(state: SectionState<WeatherReport>, style: WidgetStyle) {
  Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
    if (style.shows(WidgetPart.Clock)) WidgetClock(style)
    /* Weighted, not wrapped: a wrapped column takes the temperature's width and clips the line below. */
    if (style.shows(WidgetPart.Weather)) {
      Column(modifier = GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.End) {
        WeatherHeader(state)
      }
    }
  }
}

/* Samsung Clock answers ACTION_SHOW_ALARMS; its launcher intent covers a build that does not. */
private fun clockIntent(context: Context): Intent =
  (context.firstResolvable(
      Intent(AlarmClock.ACTION_SHOW_ALARMS),
      context.launchIntentFor(SAMSUNG_CLOCK),
    ) ?: Intent(AlarmClock.ACTION_SHOW_ALARMS))
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

private const val SAMSUNG_CLOCK = "com.sec.android.app.clockpackage"
private const val PERCENT = 100f

/* The sizes in widget_clock.xml, which the style scales. */
private const val CLOCK_DATE_SP = 16f
private const val CLOCK_TIME_SP = 52f
