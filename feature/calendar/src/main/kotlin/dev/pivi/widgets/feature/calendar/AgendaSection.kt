package dev.pivi.widgets.feature.calendar

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.unit.ColorProvider
import dev.pivi.widgets.core.designsystem.SectionCard
import dev.pivi.widgets.core.designsystem.SectionStateContent
import dev.pivi.widgets.core.designsystem.WidgetTokens
import dev.pivi.widgets.core.designsystem.bodyStyle
import dev.pivi.widgets.core.designsystem.captionStyle
import dev.pivi.widgets.core.designsystem.widgetTextStyle
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The coming week's events, day by day: a date line, then each event with its color, start time and
 * title. Tapping an event opens its day in the calendar app. It shows as many lines as fit a Glance
 * column; the last one says how many more there are.
 */
@Composable
public fun AgendaSection(
  state: SectionState<Agenda>,
  modifier: GlanceModifier = GlanceModifier,
) {
  SectionStateContent(state, Section.Calendar, modifier) { agenda ->
    val context = LocalContext.current
    SectionCard(modifier = modifier) {
      Column(modifier = GlanceModifier.fillMaxSize()) {
        Text(
          text = context.getString(R.string.calendar_agenda_title),
          style = widgetTextStyle(WidgetTokens.title, fontWeight = FontWeight.Bold),
          maxLines = 1,
        )
        val lines = agendaLines(agenda.days)
        if (lines.isEmpty()) {
          Text(
            text = context.getString(R.string.calendar_agenda_empty),
            style = captionStyle(),
            modifier = GlanceModifier.padding(top = 4.dp),
          )
        }
        val shown = if (lines.size > MAX_LINES) lines.take(MAX_LINES - 1) else lines
        shown.forEach { line ->
          when (line) {
            is AgendaLine.Day -> DayLine(line.day)
            is AgendaLine.Event -> EventRow(line.day, line.event, agenda.zone)
          }
        }
        if (lines.size > MAX_LINES) {
          val hidden = lines.drop(MAX_LINES - 1).count { it is AgendaLine.Event }
          Text(
            text = context.resources.getQuantityString(R.plurals.calendar_more, hidden, hidden),
            style = captionStyle(),
            maxLines = 1,
          )
        }
      }
    }
  }
}

/** One line of the agenda: a day's heading or one of its events. */
internal sealed interface AgendaLine {
  /** The day's heading. */
  data class Day(val day: CalendarDay) : AgendaLine

  /** An event under its day. */
  data class Event(val day: CalendarDay, val event: CalendarEvent) : AgendaLine
}

/** The agenda flattened into lines, so the section can cap them at what a column holds. */
internal fun agendaLines(days: List<CalendarDay>): List<AgendaLine> = days.flatMap { day ->
  listOf(AgendaLine.Day(day)) + day.events.map { AgendaLine.Event(day, it) }
}

@Composable
private fun DayLine(day: CalendarDay) {
  val context = LocalContext.current
  val label =
    if (day.isToday) context.getString(R.string.calendar_agenda_today)
    else day.date.format(DateTimeFormatter.ofPattern(DAY_PATTERN, context.locale()))
  Text(
    text = label,
    style =
      widgetTextStyle(
        WidgetTokens.caption,
        color =
          if (day.isToday) GlanceTheme.colors.primary else GlanceTheme.colors.onSurfaceVariant,
        fontWeight = FontWeight.Bold,
      ),
    modifier = GlanceModifier.padding(top = 6.dp),
    maxLines = 1,
  )
}

@Composable
private fun EventRow(day: CalendarDay, event: CalendarEvent, zone: ZoneId) {
  val context = LocalContext.current
  val time =
    event.start?.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
      ?: context.getString(R.string.calendar_agenda_all_day)
  val description = "$time, ${event.title}"
  Row(
    modifier =
      GlanceModifier.fillMaxWidth()
        .padding(top = 2.dp)
        .clickable(actionStartActivity(openDayIntent(context, day, zone)))
        .semantics { contentDescription = description },
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        GlanceModifier.width(3.dp)
          .height(16.dp)
          .background(ColorProvider(Color(event.color)))
          .cornerRadius(2.dp)
    ) {}
    Text(
      text = time,
      style = captionStyle(),
      modifier = GlanceModifier.width(TIME_WIDTH).padding(start = 6.dp),
      maxLines = 1,
    )
    Text(text = event.title, style = bodyStyle(), maxLines = 1)
  }
}

private fun android.content.Context.locale() = resources.configuration.locales[0]

/* A Glance column takes ten children: the title and up to nine lines. */
private const val MAX_LINES = 9
private const val DAY_PATTERN = "EEEE d MMMM"
private val TIME_WIDTH = 64.dp
