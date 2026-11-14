package dev.pivi.widgets.feature.weather

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.Text
import dev.pivi.widgets.core.common.firstResolvable
import dev.pivi.widgets.core.designsystem.R as DesignR
import dev.pivi.widgets.core.designsystem.SectionStateContent
import dev.pivi.widgets.core.designsystem.WidgetIcon
import dev.pivi.widgets.core.designsystem.WidgetTokens
import dev.pivi.widgets.core.designsystem.captionStyle
import dev.pivi.widgets.core.designsystem.widgetTextStyle
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.core.model.TemperatureUnit
import kotlin.math.roundToInt

/**
 * The current weather: condition, temperature, today's range and the place, with the section's
 * Loading/NeedsSetup/Error placeholder in its place until there is data.
 */
@Composable
public fun WeatherHeader(
  state: SectionState<WeatherReport>,
  modifier: GlanceModifier = GlanceModifier,
) {
  SectionStateContent(state, Section.Weather, modifier) { report ->
    val context = LocalContext.current
    val description = description(context, report)
    Column(
      modifier =
        GlanceModifier.clickable(openForecastAction(context, report.place)).semantics {
          contentDescription = description
        },
      horizontalAlignment = Alignment.End,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        WidgetIcon(
          report.condition.icon(report.isDay),
          size = WidgetTokens.displayIcon,
          color = null,
        )
        Spacer(GlanceModifier.width(6.dp))
        Text(
          text = report.unit.format(report.temperature),
          style = widgetTextStyle(WidgetTokens.display),
          maxLines = 1,
        )
      }
      val range =
        if (report.high != null && report.low != null) {
          context.getString(
            R.string.weather_range,
            report.unit.format(report.high),
            report.unit.format(report.low),
          ) + " · "
        } else {
          ""
        }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = range, style = captionStyle(), maxLines = 1)
        if (report.rainChance != null) {
          WidgetIcon(
            DesignR.drawable.ic_water_drop,
            size = WidgetTokens.icon * 3 / 4,
            color = GlanceTheme.colors.primary,
          )
          Text(
            text = context.getString(R.string.weather_rain_chance, report.rainChance) + " · ",
            style = captionStyle(),
            maxLines = 1,
          )
        }
        if (report.followsPhone) {
          WidgetIcon(
            DesignR.drawable.ic_location_on,
            size = WidgetTokens.icon * 3 / 4,
            color = GlanceTheme.colors.onSurfaceVariant,
          )
        }
        Text(text = report.place, style = captionStyle(), maxLines = 1)
      }
      if (report.stale) {
        Text(
          text =
            context.resources.getQuantityString(
              R.plurals.weather_updated_ago,
              report.ageHours,
              report.ageHours,
            ),
          style = captionStyle(),
          maxLines = 1,
        )
      }
    }
  }
}

/**
 * The current weather for a 2x2 widget: the condition icon over the temperature, and the place and
 * chance of rain below. Tapping opens the forecast, as the header does.
 */
@Composable
public fun WeatherCompact(
  state: SectionState<WeatherReport>,
  modifier: GlanceModifier = GlanceModifier,
) {
  SectionStateContent(state, Section.Weather, modifier) { report ->
    val context = LocalContext.current
    val description = description(context, report)
    Column(
      modifier =
        modifier.clickable(openForecastAction(context, report.place)).semantics {
          contentDescription = description
        },
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        WidgetIcon(
          report.condition.icon(report.isDay),
          size = WidgetTokens.displayIcon,
          color = null,
        )
        Text(
          text = report.unit.format(report.temperature),
          style = widgetTextStyle(WidgetTokens.display),
          maxLines = 1,
        )
      }
      val rain =
        report.rainChance?.let { " · " + context.getString(R.string.weather_rain_chance, it) }
      Text(text = report.place + rain.orEmpty(), style = captionStyle(), maxLines = 1)
    }
  }
}

private fun description(context: Context, report: WeatherReport): String =
  context.getString(
    R.string.weather_header_description,
    report.place,
    context.getString(report.condition.label()),
    report.unit.format(report.temperature),
  ) +
    report.rainChance
      ?.let { " " + context.getString(R.string.weather_rain_chance_description, it) }
      .orEmpty()

private fun TemperatureUnit.format(celsius: Double): String =
  "${fromCelsius(celsius).roundToInt()}°"

private fun WeatherCondition.icon(isDay: Boolean): Int =
  when (this) {
    WeatherCondition.Clear ->
      if (isDay) DesignR.drawable.ic_w_sunny else DesignR.drawable.ic_w_clear_night
    WeatherCondition.PartlyCloudy ->
      if (isDay) DesignR.drawable.ic_w_partly_cloudy else DesignR.drawable.ic_w_cloud
    WeatherCondition.Cloudy -> DesignR.drawable.ic_w_cloud
    WeatherCondition.Fog -> DesignR.drawable.ic_w_fog
    WeatherCondition.Drizzle -> DesignR.drawable.ic_w_drizzle
    WeatherCondition.Rain -> DesignR.drawable.ic_w_rain
    WeatherCondition.Snow -> DesignR.drawable.ic_w_snow
    WeatherCondition.Thunderstorm -> DesignR.drawable.ic_w_thunderstorm
  }

private fun WeatherCondition.label(): Int =
  when (this) {
    WeatherCondition.Clear -> R.string.weather_clear
    WeatherCondition.PartlyCloudy -> R.string.weather_partly_cloudy
    WeatherCondition.Cloudy -> R.string.weather_cloudy
    WeatherCondition.Fog -> R.string.weather_fog
    WeatherCondition.Drizzle -> R.string.weather_drizzle
    WeatherCondition.Rain -> R.string.weather_rain
    WeatherCondition.Snow -> R.string.weather_snow
    WeatherCondition.Thunderstorm -> R.string.weather_thunderstorm
  }

/*
 * Samsung Weather has no launcher entry (it lives in the widget and the edge panel), so its main
 * activity is named explicitly; without it, a web forecast for the place.
 */
private fun openForecastAction(context: Context, place: String): Action {
  val web = Intent(Intent.ACTION_VIEW, (WEB_FORECAST + Uri.encode("weather $place")).toUri())
  val samsung = Intent(Intent.ACTION_MAIN).setClassName(SAMSUNG_WEATHER, SAMSUNG_WEATHER_MAIN)
  val intent = context.firstResolvable(samsung, web) ?: web
  return actionStartActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private const val SAMSUNG_WEATHER = "com.sec.android.daemonapp"
private const val SAMSUNG_WEATHER_MAIN = "com.sec.android.daemonapp.app.MainActivity"
private const val WEB_FORECAST = "https://www.google.com/search?q="
