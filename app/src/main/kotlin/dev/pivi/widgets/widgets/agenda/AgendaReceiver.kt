package dev.pivi.widgets.widgets.agenda

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/** The broadcast receiver the launcher talks to for the agenda widget. */
public class AgendaReceiver : GlanceAppWidgetReceiver() {
  override val glanceAppWidget: GlanceAppWidget = AgendaWidget()
}
