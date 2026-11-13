package dev.pivi.widgets.feature.alarms

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.core.net.toUri
import dagger.hilt.android.AndroidEntryPoint
import dev.pivi.widgets.core.common.ApplicationScope
import dev.pivi.widgets.core.common.RefreshWidgets
import java.io.IOException
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Rings an alarm: sound on the alarm stream, vibration, and a full-screen notification that opens
 * [RingingActivity] over the lock screen. A foreground service, so the sound keeps going when the
 * owner is using the phone and the full-screen intent shows only as a heads-up. It runs as
 * `systemExempted`, the type Android allows apps holding `USE_EXACT_ALARM`.
 */
@AndroidEntryPoint
public class AlarmRingingService : Service() {
  @Inject internal lateinit var repository: AlarmRepository
  @Inject internal lateinit var refreshWidgets: RefreshWidgets
  @Inject @ApplicationScope internal lateinit var scope: CoroutineScope

  private var player: MediaPlayer? = null
  private var ringingId: Long = -1

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val id = intent?.getLongExtra(AlarmReceiver.EXTRA_ID, -1) ?: -1
    when (intent?.action) {
      ACTION_RING -> start(id)
      ACTION_SNOOZE -> finish { repository.snooze(id) }
      else -> finish {}
    }
    return START_NOT_STICKY
  }

  private fun start(id: Long) {
    /* startForeground must come within seconds of the start, before any database read. */
    val ringing = notification(id, getString(R.string.alarm_ringing))
    /* Service types are required from Android 14; Android 13 starts the same service untyped. */
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      startForeground(NOTIFICATION_ID, ringing, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
    } else {
      startForeground(NOTIFICATION_ID, ringing)
    }
    stopSound()
    ringingId = id
    scope.launch {
      val alarm = repository.get(id)
      repository.onRang(id)
      refreshWidgets.refresh()
      val title =
        alarm?.label?.ifBlank { null }
          ?: alarm?.time?.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
          ?: getString(R.string.alarm_ringing)
      getSystemService(NotificationManager::class.java)
        .notify(NOTIFICATION_ID, notification(id, title))
      play(alarm?.ringtone?.toUri(), alarm?.vibrate ?: true)
    }
  }

  private fun play(ringtone: Uri?, vibrate: Boolean) {
    val attributes =
      AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    val default = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
    /* A deleted custom ringtone falls back to the default rather than ringing silently. */
    player =
      listOfNotNull(ringtone, default).firstNotNullOfOrNull { uri ->
        try {
          MediaPlayer().apply {
            setAudioAttributes(attributes)
            setWakeMode(this@AlarmRingingService, PowerManager.PARTIAL_WAKE_LOCK)
            setDataSource(this@AlarmRingingService, uri)
            isLooping = true
            prepare()
            start()
          }
        } catch (_: IOException) {
          null
        } catch (_: IllegalStateException) {
          null
        }
      }
    if (vibrate) {
      getSystemService(VibratorManager::class.java)
        .defaultVibrator
        .vibrate(
          VibrationEffect.createWaveform(VibrationPattern, 0),
          VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM),
        )
    }
  }

  private fun finish(action: suspend () -> Unit) {
    stopSound()
    stopForeground(STOP_FOREGROUND_REMOVE)
    scope.launch {
      action()
      refreshWidgets.refresh()
    }
    sendBroadcast(Intent(ACTION_FINISHED).setPackage(packageName))
    stopSelf()
  }

  private fun stopSound() {
    player?.release()
    player = null
    getSystemService(VibratorManager::class.java).defaultVibrator.cancel()
  }

  override fun onDestroy() {
    stopSound()
    super.onDestroy()
  }

  private fun notification(id: Long, title: String): Notification {
    val manager = getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(
      NotificationChannel(
          CHANNEL,
          getString(R.string.alarm_channel),
          NotificationManager.IMPORTANCE_HIGH,
        )
        .apply { setSound(null, null) }
    )
    val fullScreen =
      PendingIntent.getActivity(
        this,
        id.toInt(),
        Intent(this, RingingActivity::class.java)
          .putExtra(AlarmReceiver.EXTRA_ID, id)
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    return Notification.Builder(this, CHANNEL)
      .setSmallIcon(R.drawable.alarm_ic_notification)
      .setContentTitle(title)
      .setCategory(Notification.CATEGORY_ALARM)
      .setOngoing(true)
      .setFullScreenIntent(fullScreen, true)
      .setContentIntent(fullScreen)
      .addAction(
        Notification.Action.Builder(
            null,
            getString(R.string.alarm_snooze),
            servicePending(this, id, ACTION_SNOOZE),
          )
          .build()
      )
      .addAction(
        Notification.Action.Builder(
            null,
            getString(R.string.alarm_dismiss),
            servicePending(this, id, ACTION_DISMISS),
          )
          .build()
      )
      .build()
  }

  internal companion object {
    private const val ACTION_RING = "dev.pivi.widgets.alarm.RING"
    private const val ACTION_SNOOZE = "dev.pivi.widgets.alarm.SNOOZE"
    private const val ACTION_DISMISS = "dev.pivi.widgets.alarm.DISMISS"

    /** Sent when ringing stops, so an open [RingingActivity] closes too. */
    const val ACTION_FINISHED = "dev.pivi.widgets.alarm.FINISHED"
    private const val CHANNEL = "alarms"
    private const val NOTIFICATION_ID = 1
    private val VibrationPattern = longArrayOf(0, 800, 600)

    fun ring(context: Context, id: Long): Intent = intent(context, id, ACTION_RING)

    fun snooze(context: Context, id: Long): Intent = intent(context, id, ACTION_SNOOZE)

    fun dismiss(context: Context, id: Long): Intent = intent(context, id, ACTION_DISMISS)

    private fun intent(context: Context, id: Long, action: String): Intent =
      Intent(context, AlarmRingingService::class.java)
        .setAction(action)
        .putExtra(AlarmReceiver.EXTRA_ID, id)

    private fun servicePending(context: Context, id: Long, action: String): PendingIntent =
      PendingIntent.getService(
        context,
        id.toInt(),
        intent(context, id, action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
  }
}
