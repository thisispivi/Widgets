package dev.pivi.widgets.widgets

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.UserManager
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.core.common.RefreshWidgets
import dev.pivi.widgets.widgets.dashboard.DashboardReceiver
import dev.pivi.widgets.widgets.dashboard.DashboardWidget
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The single place that redraws widgets. Workers, receivers and widget actions all end here, so a
 * new widget is added to [refresh] and nowhere else.
 */
@Singleton
public class WidgetRefresher
@Inject
constructor(@param:ApplicationContext private val context: Context) : RefreshWidgets {
  override suspend fun refresh() {
    /* Before the first unlock (an alarm after a reboot) Glance's state files are unreadable. */
    if (!context.getSystemService(UserManager::class.java).isUserUnlocked) return
    DashboardWidget().updateAll(context)
  }

  /**
   * Publishes the generated picker previews (Android 15+). The call is rate limited to a couple per
   * hour, which an app start stays well inside.
   */
  /* `false` only means the rate limit was hit; the next app start publishes again. */
  @SuppressLint("CheckResult")
  public suspend fun publishPreviews() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
      GlanceAppWidgetManager(context).setWidgetPreviews(DashboardReceiver::class)
    }
  }
}
