package dev.pivi.widgets.widgets

import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Build
import android.widget.RemoteViews
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.composeForPreview
import androidx.glance.appwidget.runComposition
import androidx.glance.appwidget.state.getAppWidgetState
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
import dev.pivi.widgets.widgets.weather.WeatherReceiver
import dev.pivi.widgets.widgets.weather.WeatherWidget
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.reflect.KClass
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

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

  /**
   * [info]'s widget drawn with the stored data, for the in-app gallery. With [placed], the id of a
   * copy on the home screen, it is drawn as that copy: its size and its own style, accent included.
   * Otherwise it is the picker preview in the default style. It does not depend on the system's
   * generated previews, which are rate limited and may be absent.
   */
  internal suspend fun preview(info: AppWidgetProviderInfo, placed: Int?): RemoteViews? =
    widgets
      .firstOrNull { (_, receiver) -> receiver.java.name == info.provider.className }
      ?.let { (factory, _) ->
        val widget = factory()
        placed?.let { placedFrame(widget, it) }
          ?: widget.composeForPreview(
            context,
            AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
            info,
          )
      }

  /*
   * The placed copy as its own session draws it: its options and stored state, so its style.
   * The first frame shows the calendar's placeholder month; the frame once the events are in is
   * the one the home screen shows, so the frames are left to settle. `null` past the time limit.
   * runComposition is experimental in Glance 1.2; only the gallery uses it, and it falls
   * back to the picker preview after the time limit.
   */
  @OptIn(FlowPreview::class, ExperimentalGlanceApi::class)
  private suspend fun placedFrame(widget: GlanceAppWidget, placed: Int): RemoteViews? {
    val id = GlanceAppWidgetManager(context).getGlanceIdBy(placed)
    return withTimeoutOrNull(PREVIEW_LIMIT) {
      widget
        .runComposition(
          context,
          id = id,
          options = AppWidgetManager.getInstance(context).getAppWidgetOptions(placed),
          state = widget.stateDefinition?.let { getAppWidgetState(context, it, id) },
        )
        .debounce(PREVIEW_SETTLE)
        .first()
    }
  }

  private companion object {
    val PREVIEW_SETTLE = 300.milliseconds
    val PREVIEW_LIMIT = 3.seconds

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
      )
  }
}
