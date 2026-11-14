package dev.pivi.widgets.widgets.clock

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/** The broadcast receiver the launcher talks to for the clock widget. */
public class ClockReceiver : GlanceAppWidgetReceiver() {
  override val glanceAppWidget: GlanceAppWidget = ClockWidget()
}
