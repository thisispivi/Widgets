package dev.pivi.widgets.feature.weather

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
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
import androidx.glance.layout.fillMaxWidth
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dev.pivi.widgets.core.common.firstResolvable
import dev.pivi.widgets.core.common.launchIntentFor
import dev.pivi.widgets.core.designsystem.SectionCard
import dev.pivi.widgets.core.designsystem.SectionStateContent
import dev.pivi.widgets.core.designsystem.WidgetTokens
import dev.pivi.widgets.core.designsystem.bodyStyle
import dev.pivi.widgets.core.designsystem.captionStyle
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.core.model.TemperatureUnit
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * The header's weather: condition, temperature, today's range and the place. It also carries the
 * section's Loading/NeedsSetup/Error placeholder; the strip and the tomorrow row stay empty until
 * there is data, so the widget does not repeat "set up weather" three times.
 */
@Composable
public fun WeatherHeader(
  state: SectionState<WeatherReport>,
  modifier: GlanceModifier = GlanceModifier,
) {
  SectionStateContent(state, Section.Weather, modifier) { report ->
    val context = LocalContext.current
    val description =
      context.getString(
        R.string.weather_header_description,
        report.place,
        context.getString(report.condition.label()),
        report.unit.format(report.temperature),
      )
    Column(
      modifier =
        GlanceModifier.clickable(openForecastAction(context, report.place)).semantics {
          contentDescription = description
        },
      horizontalAlignment = Alignment.End,
    ) {
      Text(
        text = "${report.condition.emoji(report.isDay)} ${report.unit.format(report.temperature)}",
        style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = WidgetTokens.display),
        maxLines = 1,
      )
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
      Text(text = range + report.place, style = captionStyle(), maxLines = 1)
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

/** The next [slots] hours. Renders nothing until the forecast is ready (see [WeatherHeader]). */
@Composable
public fun HourlyStrip(
  state: SectionState<WeatherReport>,
  slots: Int,
  modifier: GlanceModifier = GlanceModifier,
) {
  val report = (state as? SectionState.Ready)?.value ?: return
  val context = LocalContext.current
  SectionCard(modifier = modifier, onClick = openForecastAction(context, report.place)) {
    Row(modifier = GlanceModifier.fillMaxWidth()) {
      report.hours.take(slots).forEach { slot ->
        val time = slot.time.format(HourFormat)
        val description =
          context.getString(
            R.string.weather_hour_description,
            time,
            report.unit.format(slot.temperature),
            context.getString(slot.condition.label()),
          )
        Column(
          modifier = GlanceModifier.defaultWeight().semantics { contentDescription = description },
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(time, style = captionStyle(), maxLines = 1)
          Text(slot.condition.emoji(isDay = true), style = bodyStyle(), maxLines = 1)
          Text(report.unit.format(slot.temperature), style = bodyStyle(), maxLines = 1)
        }
      }
    }
  }
}

/** Tomorrow's morning and afternoon. Renders nothing without data, like [HourlyStrip]. */
@Composable
public fun TomorrowRow(
  state: SectionState<WeatherReport>,
  modifier: GlanceModifier = GlanceModifier,
) {
  val report = (state as? SectionState.Ready)?.value ?: return
  val context = LocalContext.current
  val parts =
    listOfNotNull(
      report.morning?.let { context.getString(R.string.weather_morning) to it },
      report.afternoon?.let { context.getString(R.string.weather_afternoon) to it },
    )
  if (parts.isEmpty()) return
  val text =
    context.getString(R.string.weather_tomorrow) +
      "  " +
      parts.joinToString("  ·  ") { (name, part) ->
        "$name ${part.condition.emoji(isDay = true)} ${report.unit.formatRange(part.min, part.max)}"
      }
  val description =
    context.getString(R.string.weather_tomorrow) +
      ": " +
      parts.joinToString(", ") { (name, part) ->
        "$name ${context.getString(part.condition.label())} ${report.unit.formatRange(part.min, part.max)}"
      }
  SectionCard(
    modifier = modifier,
    onClick = openForecastAction(context, report.place),
    contentDescription = description,
  ) {
    Text(text = text, style = captionStyle(), maxLines = 1)
  }
}

private val HourFormat = DateTimeFormatter.ofPattern("HH")

private fun TemperatureUnit.format(celsius: Double): String =
  "${fromCelsius(celsius).roundToInt()}°"

private fun TemperatureUnit.formatRange(min: Double, max: Double): String =
  "${fromCelsius(min).roundToInt()}°–${format(max)}"

private fun WeatherCondition.emoji(isDay: Boolean): String =
  when (this) {
    WeatherCondition.Clear -> if (isDay) "☀" else "🌙"
    WeatherCondition.PartlyCloudy -> "⛅"
    WeatherCondition.Cloudy -> "☁"
    WeatherCondition.Fog -> "🌫"
    WeatherCondition.Drizzle -> "🌦"
    WeatherCondition.Rain -> "🌧"
    WeatherCondition.Snow -> "🌨"
    WeatherCondition.Thunderstorm -> "⛈"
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

/* Samsung Weather when installed; otherwise a web forecast for the place. */
private fun openForecastAction(context: Context, place: String): Action {
  val web = Intent(Intent.ACTION_VIEW, (WEB_FORECAST + Uri.encode("weather $place")).toUri())
  val intent = context.firstResolvable(context.launchIntentFor(SAMSUNG_WEATHER), web) ?: web
  return actionStartActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private const val SAMSUNG_WEATHER = "com.sec.android.daemonapp"
private const val WEB_FORECAST = "https://www.google.com/search?q="
