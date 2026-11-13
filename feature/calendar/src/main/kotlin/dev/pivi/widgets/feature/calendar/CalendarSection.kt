package dev.pivi.widgets.feature.calendar

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.pivi.widgets.core.common.RefreshWidgets
import dev.pivi.widgets.core.common.firstResolvable
import dev.pivi.widgets.core.designsystem.SectionCard
import dev.pivi.widgets.core.designsystem.SectionStateContent
import dev.pivi.widgets.core.designsystem.WidgetTokens
import dev.pivi.widgets.core.designsystem.bodyStyle
import dev.pivi.widgets.core.designsystem.captionStyle
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle as DateTextStyle

/** This widget instance's month offset from the current month; Glance state, per instance. */
internal val MonthOffsetKey = intPreferencesKey("calendar_month_offset")

/**
 * The month grid with `‹ ›` paging. Each widget instance pages on its own, so the offset is read
 * from Glance state here rather than from the app's data.
 */
@Composable
public fun CalendarSection(
  repository: CalendarRepository,
  modifier: GlanceModifier = GlanceModifier,
) {
  val offset = currentState(MonthOffsetKey) ?: 0
  val state by remember(offset) { repository.month(offset) }.collectAsState(SectionState.Loading)
  CalendarSection(state, modifier)
}

/**
 * The month grid for an already-collected [state], for the picker preview (which has no Glance
 * state) and for tests.
 */
@Composable
public fun CalendarSection(
  state: SectionState<MonthGrid>,
  modifier: GlanceModifier = GlanceModifier,
) {
  SectionStateContent(state, Section.Calendar, modifier) { grid ->
    val locale = LocalContext.current.resources.configuration.locales[0]
    SectionCard(modifier = modifier) {
      Column(modifier = GlanceModifier.fillMaxSize()) {
        MonthHeader(grid)
        Row(modifier = GlanceModifier.fillMaxWidth()) {
          grid.weekdays.forEach {
            Text(
              text = it.getDisplayName(DateTextStyle.SHORT, locale).take(2),
              style = captionStyle().copy(textAlign = TextAlign.Center),
              modifier = GlanceModifier.defaultWeight(),
            )
          }
        }
        grid.weeks.forEach { week ->
          Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
            week.forEach { day ->
              if (day == null) Box(GlanceModifier.defaultWeight()) {} else DayCell(day)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MonthHeader(grid: MonthGrid) {
  val context = LocalContext.current
  Row(
    modifier = GlanceModifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    PageButton("‹", -1, context.getString(R.string.calendar_previous_month))
    Text(
      text = grid.month.format(MonthTitle),
      style = bodyStyle(bold = true).copy(textAlign = TextAlign.Center),
      modifier =
        GlanceModifier.defaultWeight()
          .clickable(actionRunCallback<ShiftMonthAction>(actionParametersOf(Delta to 0)))
          .semantics { contentDescription = context.getString(R.string.calendar_this_month) },
    )
    PageButton("›", 1, context.getString(R.string.calendar_next_month))
  }
}

@Composable
private fun PageButton(label: String, delta: Int, description: String) {
  Box(
    modifier =
      GlanceModifier.size(WidgetTokens.minTouch, 32.dp)
        .clickable(actionRunCallback<ShiftMonthAction>(actionParametersOf(Delta to delta)))
        .semantics { contentDescription = description },
    contentAlignment = Alignment.Center,
  ) {
    Text(label, style = bodyStyle(bold = true))
  }
}

@Composable
private fun androidx.glance.layout.RowScope.DayCell(day: CalendarDay) {
  val context = LocalContext.current
  val colors = GlanceTheme.colors
  val description =
    day.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)) +
      if (day.hasEvents) context.getString(R.string.calendar_has_events) else ""
  Box(
    modifier =
      GlanceModifier.defaultWeight()
        .fillMaxHeight()
        .clickable(actionStartActivity(openDayIntent(context, day)))
        .semantics { contentDescription = description },
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      val number =
        TextStyle(
          color = if (day.isToday) colors.onPrimary else colors.onSurface,
          fontSize = WidgetTokens.caption,
          fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
          textAlign = TextAlign.Center,
        )
      val dayModifier =
        if (day.isToday) {
          GlanceModifier.width(24.dp).background(colors.primary).cornerRadius(12.dp)
        } else {
          GlanceModifier.width(24.dp)
        }
      Text(day.date.dayOfMonth.toString(), style = number, modifier = dayModifier, maxLines = 1)
      Text(
        text = if (day.hasEvents) "•" else " ",
        style = TextStyle(color = colors.primary, fontSize = WidgetTokens.caption),
        modifier = GlanceModifier.height(12.dp),
        maxLines = 1,
      )
    }
  }
}

private val MonthTitle = DateTimeFormatter.ofPattern("LLLL yyyy")

/* Google Calendar opens a day from this URI; any other calendar app that handles it also works. */
private fun openDayIntent(context: Context, day: CalendarDay): Intent {
  val millis = day.date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
  val uri = ("content://com.android.calendar/time/$millis").toUri()
  val google = Intent(Intent.ACTION_VIEW, uri).setPackage(GOOGLE_CALENDAR)
  return (context.firstResolvable(google) ?: Intent(Intent.ACTION_VIEW, uri)).addFlags(
    Intent.FLAG_ACTIVITY_NEW_TASK
  )
}

private const val GOOGLE_CALENDAR = "com.google.android.calendar"
private val Delta = ActionParameters.Key<Int>("delta")

/** Pages this widget instance's month; a delta of 0 goes back to the current month. */
public class ShiftMonthAction : ActionCallback {
  override suspend fun onAction(
    context: Context,
    glanceId: GlanceId,
    parameters: ActionParameters,
  ) {
    val delta = parameters[Delta] ?: 0
    updateAppWidgetState(context, glanceId) { prefs ->
      prefs[MonthOffsetKey] = if (delta == 0) 0 else (prefs[MonthOffsetKey] ?: 0) + delta
    }
    EntryPointAccessors.fromApplication<CalendarEntryPoint>(context).refreshWidgets().refresh()
  }
}

/** How a widget action, which Hilt cannot inject, reaches the refresher. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface CalendarEntryPoint {
  fun refreshWidgets(): RefreshWidgets
}
