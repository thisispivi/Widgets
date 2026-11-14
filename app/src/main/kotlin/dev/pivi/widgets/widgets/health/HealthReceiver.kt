package dev.pivi.widgets.widgets.health

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/** The broadcast receiver the launcher talks to for the health widget. */
public class HealthReceiver : GlanceAppWidgetReceiver() {
  override val glanceAppWidget: GlanceAppWidget = HealthWidget()
}
