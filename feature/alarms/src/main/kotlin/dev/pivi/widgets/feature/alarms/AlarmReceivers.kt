package dev.pivi.widgets.feature.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import dev.pivi.widgets.core.common.ApplicationScope
import dev.pivi.widgets.core.common.RefreshWidgets
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * `AlarmManager` fires here; ringing moves straight into [AlarmRingingService], because a receiver
 * has seconds to live and an alarm rings until the owner answers it.
 */
public class AlarmReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val id = intent.getLongExtra(EXTRA_ID, -1)
    if (id < 0) return
    context.startForegroundService(AlarmRingingService.ring(context, id))
  }

  internal companion object {
    const val EXTRA_ID = "alarm_id"
  }
}

/**
 * Re-registers every alarm when the system forgets them (reboot, including before the first unlock)
 * or when their times move (clock or zone change, app update).
 */
@AndroidEntryPoint
public class AlarmRescheduleReceiver : BroadcastReceiver() {
  @Inject internal lateinit var repository: AlarmRepository
  @Inject internal lateinit var refreshWidgets: RefreshWidgets
  @Inject @ApplicationScope internal lateinit var scope: CoroutineScope

  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action !in Actions) return
    val pending = goAsync()
    scope.launch {
      try {
        repository.rescheduleAll()
        refreshWidgets.refresh()
      } finally {
        pending.finish()
      }
    }
  }

  private companion object {
    val Actions =
      setOf(
        Intent.ACTION_LOCKED_BOOT_COMPLETED,
        Intent.ACTION_BOOT_COMPLETED,
        Intent.ACTION_TIME_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED,
        Intent.ACTION_MY_PACKAGE_REPLACED,
      )
  }
}
