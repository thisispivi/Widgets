package dev.pivi.widgets.widgets

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.updateAll
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.core.common.RefreshWidgets
import dev.pivi.widgets.widgets.agenda.AgendaReceiver
import dev.pivi.widgets.widgets.agenda.AgendaWidget
import dev.pivi.widgets.widgets.calendar.CalendarReceiver
import dev.pivi.widgets.widgets.calendar.CalendarWidget
import dev.pivi.widgets.widgets.clock.ClockReceiver
import dev.pivi.widgets.widgets.clock.ClockWidget
import dev.pivi.widgets.widgets.dashboard.DashboardReceiver
import dev.pivi.widgets.widgets.dashboard.DashboardWidget
import dev.pivi.widgets.widgets.health.HealthReceiver
import dev.pivi.widgets.widgets.health.HealthWidget
import dev.pivi.widgets.widgets.light.LightReceiver
import dev.pivi.widgets.widgets.light.LightWidget
import dev.pivi.widgets.widgets.mail.MailReceiver
import dev.pivi.widgets.widgets.mail.MailWidget
import dev.pivi.widgets.widgets.weather.WeatherReceiver
import dev.pivi.widgets.widgets.weather.WeatherWidget
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.reflect.KClass

/**
 * The single place that redraws widgets. Workers, receivers and widget actions all end here, so a
 * new widget is added to [widgets] and nowhere else.
 */
@Singleton
public class WidgetRefresher
@Inject
constructor(@param:ApplicationContext private val context: Context) : RefreshWidgets {
  /* updateAll skips a widget kind that is not placed, so redrawing every kind costs nothing extra. */
  override suspend fun refresh() {
    widgets.forEach { (widget, _) -> widget().updateAll(context) }
  }

  /**
   * Publishes the generated picker previews (Android 15+). The call is rate limited to a couple per
   * hour per widget, which an app start stays well inside.
   */
  /* `false` only means the rate limit was hit; the next app start publishes again. */
  @SuppressLint("CheckResult")
  public suspend fun publishPreviews() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
      val manager = GlanceAppWidgetManager(context)
      widgets.forEach { (_, receiver) -> manager.setWidgetPreviews(receiver) }
    }
  }

  private companion object {
    /** Every widget the app offers, with the receiver the launcher knows it by. */
    val widgets: List<Pair<() -> GlanceAppWidget, KClass<out GlanceAppWidgetReceiver>>> =
      listOf(
        ::DashboardWidget to DashboardReceiver::class,
        ::WeatherWidget to WeatherReceiver::class,
        ::ClockWidget to ClockReceiver::class,
        ::CalendarWidget to CalendarReceiver::class,
        ::AgendaWidget to AgendaReceiver::class,
        ::HealthWidget to HealthReceiver::class,
        ::LightWidget to LightReceiver::class,
        ::MailWidget to MailReceiver::class,
      )
  }
}
