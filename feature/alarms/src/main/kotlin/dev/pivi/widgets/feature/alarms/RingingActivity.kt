package dev.pivi.widgets.feature.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dagger.hilt.android.AndroidEntryPoint
import dev.pivi.widgets.core.designsystem.PiviTheme
import java.time.Clock
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject

/**
 * The screen over the lock screen while an alarm rings. It only sends the owner's answer to
 * [AlarmRingingService], which owns the sound, and closes when ringing stops from anywhere.
 */
@AndroidEntryPoint
public class RingingActivity : ComponentActivity() {
  @Inject internal lateinit var clock: Clock

  private val finished =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context, intent: Intent) {
        finish()
      }
    }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    setShowWhenLocked(true)
    setTurnScreenOn(true)
    registerReceiver(
      finished,
      IntentFilter(AlarmRingingService.ACTION_FINISHED),
      RECEIVER_NOT_EXPORTED,
    )
    val id = intent.getLongExtra(AlarmReceiver.EXTRA_ID, -1)
    setContent {
      PiviTheme {
        RingingScreen(
          now = LocalTime.now(clock),
          onSnooze = { startService(AlarmRingingService.snooze(this, id)) },
          onDismiss = { startService(AlarmRingingService.dismiss(this, id)) },
        )
      }
    }
  }

  override fun onDestroy() {
    unregisterReceiver(finished)
    super.onDestroy()
  }
}

@Composable
private fun RingingScreen(now: LocalTime, onSnooze: () -> Unit, onDismiss: () -> Unit) {
  Surface(modifier = Modifier.fillMaxSize()) {
    Column(
      modifier = Modifier.padding(32.dp),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = now.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)),
        style = MaterialTheme.typography.displayLarge,
      )
      Row(
        modifier = Modifier.padding(top = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
      ) {
        FilledTonalButton(onClick = onSnooze) { Text(stringResource(R.string.alarm_snooze)) }
        Button(onClick = onDismiss) { Text(stringResource(R.string.alarm_dismiss)) }
      }
    }
  }
}
