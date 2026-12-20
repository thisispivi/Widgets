package dev.pivi.widgets.feature.calendar

import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.unit.ColorProvider
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.pivi.widgets.core.common.RefreshWidgets
import dev.pivi.widgets.core.common.firstResolvable
import dev.pivi.widgets.core.designsystem.LocalWidgetStyle
import dev.pivi.widgets.core.designsystem.R as DesignR
import dev.pivi.widgets.core.designsystem.SectionCard
import dev.pivi.widgets.core.designsystem.SectionStateContent
import dev.pivi.widgets.core.designsystem.WidgetIcon
import dev.pivi.widgets.core.designsystem.WidgetTokens
import dev.pivi.widgets.core.designsystem.widgetLoadingColor
import dev.pivi.widgets.core.designsystem.widgetTextStyle
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle as DateTextStyle

/** This widget instance's month offset from the current month; Glance state, per instance. */
internal val MonthOffsetKey = intPreferencesKey("calendar_month_offset")

/**
 * The month grid with previous/next paging. Each widget instance pages on its own, so the offset is
 * read from Glance state here rather than from the app's data.
 */
@Composable
public fun CalendarSection(
  repository: CalendarRepository,
  modifier: GlanceModifier = GlanceModifier,
) {
  val offset = currentState(MonthOffsetKey) ?: 0
  /* The new month's grid draws at once from the placeholder; its events follow. */
  val state by
    remember(offset) { repository.month(offset) }.collectAsState(repository.placeholder(offset))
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
    val context = LocalContext.current
    val locale = context.resources.configuration.locales[0]
    SectionCard(modifier = modifier) {
      Column(modifier = GlanceModifier.fillMaxSize()) {
        /* Always the bar's height, so the grid does not jump when the events arrive. */
        if (grid.eventsLoaded) {
          Spacer(GlanceModifier.fillMaxWidth().height(LOADING_BAR))
        } else {
          LinearProgressIndicator(
            modifier =
              GlanceModifier.fillMaxWidth().height(LOADING_BAR).semantics {
                contentDescription = context.getString(R.string.calendar_loading)
              },
            color = widgetLoadingColor(),
            backgroundColor = GlanceTheme.colors.surfaceVariant,
          )
        }
        MonthHeader(grid)
        Row(modifier = GlanceModifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp)) {
          grid.weekdays.forEach {
            Text(
              text = it.getDisplayName(DateTextStyle.SHORT, locale).take(1).uppercase(locale),
              style =
                widgetTextStyle(
                  WidgetTokens.tiny,
                  color = weekdayColor(it) ?: GlanceTheme.colors.onSurfaceVariant,
                  fontWeight = FontWeight.Bold,
                  textAlign = TextAlign.Center,
                ),
              modifier = GlanceModifier.defaultWeight(),
            )
          }
        }
        Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
          grid.weeks.forEach { week ->
            Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
              Box(
                modifier =
                  GlanceModifier.fillMaxWidth()
                    .height(1.dp)
                    .background(ImageProvider(DesignR.drawable.glass_divider))
              ) {}
              Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                week.forEach { day -> DayCell(day, grid.zone) }
              }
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
  val locale = context.resources.configuration.locales[0]
  Row(
    modifier = GlanceModifier.fillMaxWidth().padding(start = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier =
        GlanceModifier.defaultWeight()
          .clickable(actionRunCallback<ShiftMonthAction>(actionParametersOf(Delta to 0)))
          .semantics { contentDescription = context.getString(R.string.calendar_this_month) },
      verticalAlignment = Alignment.Bottom,
    ) {
      Text(
        text =
          grid.month.month.getDisplayName(DateTextStyle.FULL_STANDALONE, locale).replaceFirstChar {
            it.titlecase(locale)
          },
        style = widgetTextStyle(WidgetTokens.title, fontWeight = FontWeight.Bold),
        maxLines = 1,
      )
      Text(
        text = " " + grid.month.year,
        style = widgetTextStyle(WidgetTokens.title, color = GlanceTheme.colors.onSurfaceVariant),
        maxLines = 1,
      )
    }
    PageButton(
      DesignR.drawable.ic_chevron_left,
      -1,
      context.getString(R.string.calendar_previous_month),
    )
    PageButton(
      DesignR.drawable.ic_chevron_right,
      1,
      context.getString(R.string.calendar_next_month),
    )
  }
}

/* A 48dp touch target around a round glass button, as One UI's widget arrows. */
@Composable
private fun PageButton(@DrawableRes icon: Int, delta: Int, description: String) {
  Box(
    modifier =
      GlanceModifier.size(WidgetTokens.minTouch)
        .clickable(actionRunCallback<ShiftMonthAction>(actionParametersOf(Delta to delta)))
        .semantics { contentDescription = description },
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        GlanceModifier.size(PAGE_BUTTON.dp)
          .background(ImageProvider(DesignR.drawable.glass_pill))
          .cornerRadius((PAGE_BUTTON / 2).dp),
      contentAlignment = Alignment.Center,
    ) {
      WidgetIcon(icon, size = WidgetTokens.icon)
    }
  }
}

@Composable
private fun androidx.glance.layout.RowScope.DayCell(day: CalendarDay, zone: ZoneId) {
  val context = LocalContext.current
  val colors = GlanceTheme.colors
  val description =
    (listOf(day.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))) +
        day.events.map { it.title })
      .joinToString(", ")
  Column(
    modifier =
      GlanceModifier.defaultWeight()
        .fillMaxHeight()
        .clickable(actionStartActivity(openDayIntent(context, day, zone)))
        .semantics { contentDescription = description }
        .padding(horizontal = 1.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    val number =
      widgetTextStyle(
        WidgetTokens.caption,
        color =
          when {
            day.isToday -> colors.onPrimary
            !day.inMonth -> Faded
            else -> weekdayColor(day.date.dayOfWeek) ?: colors.onSurface
          },
        fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium,
        textAlign = TextAlign.Center,
      )
    /*
     * Every day sets a background, transparent unless today: the launcher reuses the cell views on
     * a redraw, and a day that sets none keeps the pill it had when it was today.
     */
    val dayModifier =
      GlanceModifier.width(26.dp)
        .background(if (day.isToday) colors.primary else NoBackground)
        .cornerRadius(13.dp)
    Text(day.date.dayOfMonth.toString(), style = number, modifier = dayModifier, maxLines = 1)
    /* As many lines as the widget's style allows; past that the last line says more are hidden. */
    val lines = LocalWidgetStyle.current.eventLines
    val shown = if (day.events.size > lines) day.events.take(lines - 1) else day.events
    shown.forEach { EventLine(it, faded = !day.inMonth) }
    if (day.events.size > lines) {
      Text(
        text =
          (day.events.size - (lines - 1)).let {
            context.resources.getQuantityString(R.plurals.calendar_more, it, it)
          },
        style =
          widgetTextStyle(
            WidgetTokens.tiny,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
          ),
        modifier = GlanceModifier.fillMaxWidth(),
        maxLines = 1,
      )
    }
  }
}

/*
 * The event's own color as a bar, like the calendar apps, so the title stays readable on glass. A
 * neighbouring month's day is [faded] like its number.
 */
@Composable
private fun EventLine(event: CalendarEvent, faded: Boolean) {
  Row(
    modifier = GlanceModifier.fillMaxWidth().padding(top = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        GlanceModifier.width(3.dp)
          .height(13.dp)
          .background(ColorProvider(Color(event.color).copy(alpha = if (faded) FADED else 1f)))
          .cornerRadius(2.dp)
    ) {}
    Text(
      text = event.title,
      style =
        widgetTextStyle(
          WidgetTokens.tiny,
          color = if (faded) Faded else GlanceTheme.colors.onSurface,
        ),
      modifier = GlanceModifier.padding(start = 3.dp),
      maxLines = 1,
    )
  }
}

private val LOADING_BAR = 3.dp
private const val FADED = 0.3f

/* The neighbouring months' days: the text color at low alpha, in both themes. */
private val Faded =
  ColorProvider(day = Color.Black.copy(alpha = FADED), night = Color.White.copy(alpha = FADED))
private val NoBackground = ColorProvider(Color.Transparent)
private const val PAGE_BUTTON = 32

/*
 * Weekends stand out as in One UI: Sundays in a fixed red, the convention every calendar follows,
 * and Saturdays in the theme's tertiary color: from the wallpaper, yet apart from Sunday and today.
 */
private val Sunday = Color(0xFFF2574B)

@Composable
private fun weekdayColor(day: DayOfWeek): ColorProvider? =
  when (day) {
    DayOfWeek.SUNDAY -> ColorProvider(Sunday)
    DayOfWeek.SATURDAY -> GlanceTheme.colors.tertiary
    else -> null
  }

/** Opens [day] in Google Calendar, or in any other calendar app that handles the same URI. */
internal fun openDayIntent(context: Context, day: CalendarDay, zone: ZoneId): Intent {
  val millis = day.date.atStartOfDay(zone).toInstant().toEpochMilli()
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
    /*
     * One state write, then one redraw. A second write right after the redraw (the old page-turn
     * flag) raced the session's render, and the widget could keep the frame from before the tap.
     */
    updateAppWidgetState(context, glanceId) { prefs ->
      prefs[MonthOffsetKey] = nextOffset(prefs[MonthOffsetKey] ?: 0, delta)
    }
    EntryPointAccessors.fromApplication<CalendarEntryPoint>(context).refreshWidgets().refresh()
  }
}

/** The month offset after a tap: [delta] pages from [offset], and 0 goes back to this month. */
internal fun nextOffset(offset: Int, delta: Int): Int = if (delta == 0) 0 else offset + delta

/** How a widget action, which Hilt cannot inject, reaches the refresher. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface CalendarEntryPoint {
  fun refreshWidgets(): RefreshWidgets
}
