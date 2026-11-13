package dev.pivi.widgets

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import dev.pivi.widgets.core.common.ApplicationScope
import dev.pivi.widgets.widgets.WidgetRefresher
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Redraws the widgets when the locale, the time zone or the clock changes: dates, month names and
 * "today" all depend on them, and nothing else would notice until the next scheduled refresh.
 */
@AndroidEntryPoint
public class SystemChangeReceiver : BroadcastReceiver() {
  @Inject internal lateinit var refresher: WidgetRefresher
  @Inject @ApplicationScope internal lateinit var scope: CoroutineScope

  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action !in Actions) return
    val pending = goAsync()
    scope.launch {
      try {
        refresher.refresh()
      } finally {
        pending.finish()
      }
    }
  }

  private companion object {
    val Actions =
      setOf(
        Intent.ACTION_LOCALE_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED,
        Intent.ACTION_TIME_CHANGED,
      )
  }
}
