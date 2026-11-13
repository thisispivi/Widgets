package dev.pivi.widgets.feature.alarms

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pivi.widgets.core.designsystem.PiviTopBar
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import kotlinx.coroutines.launch

/** The alarm list. [onEdit] with 0 creates a new alarm. */
@Composable
public fun AlarmListRoute(onEdit: (Long) -> Unit, onBack: () -> Unit) {
  val viewModel: AlarmsViewModel = hiltViewModel()
  val alarms by viewModel.alarms.collectAsStateWithLifecycle()
  val timeFormat = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
  val locale = LocalConfiguration.current.locales[0]
  Scaffold(
    modifier = Modifier.fillMaxSize(),
    topBar = { PiviTopBar(stringResource(R.string.alarm_list_title), onBack = onBack) },
    floatingActionButton = {
      FloatingActionButton(onClick = { onEdit(0) }) { Text(stringResource(R.string.alarm_add)) }
    },
  ) { padding ->
    LazyColumn(Modifier.padding(padding)) {
      items(alarms, key = { it.id }) { alarm ->
        ListItem(
          headlineContent = { Text(alarm.time.format(timeFormat)) },
          supportingContent = {
            Text(
              listOf(alarm.label, daysLabel(alarm.days, locale))
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            )
          },
          trailingContent = {
            Switch(checked = alarm.enabled, onCheckedChange = { viewModel.setEnabled(alarm, it) })
          },
          modifier = Modifier.clickable { onEdit(alarm.id) },
        )
      }
    }
  }
}

/** The editor for alarm [id]; 0 creates one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun AlarmEditorRoute(id: Long, onBack: () -> Unit) {
  val viewModel: AlarmsViewModel = hiltViewModel()
  LaunchedEffect(id) { viewModel.load(id) }
  val alarm by viewModel.editing.collectAsStateWithLifecycle()
  val current = alarm ?: return
  val locale = LocalConfiguration.current.locales[0]
  val time = rememberTimePickerState(current.time.hour, current.time.minute)
  LaunchedEffect(time.hour, time.minute) {
    viewModel.edit(current.copy(time = LocalTime.of(time.hour, time.minute)))
  }
  val ringtonePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      if (result.resultCode == Activity.RESULT_OK) {
        val uri =
          result.data?.getParcelableExtra(
            RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
            Uri::class.java,
          )
        viewModel.edit(current.copy(ringtone = uri?.toString()))
      }
    }
  Scaffold(
    modifier = Modifier.fillMaxSize(),
    topBar = {
      PiviTopBar(
        title = stringResource(if (id == 0L) R.string.alarm_new else R.string.alarm_edit),
        onBack = onBack,
        actions = {
          if (id != 0L) {
            TextButton(onClick = { viewModel.delete(onBack) }) {
              Text(stringResource(R.string.alarm_delete))
            }
          }
        },
      )
    },
  ) { padding ->
    Column(
      modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      TimeInput(state = time)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DayOfWeek.entries.forEach { day ->
          FilterChip(
            selected = day in current.days,
            onClick = {
              val days = if (day in current.days) current.days - day else current.days + day
              viewModel.edit(current.copy(days = days))
            },
            label = { Text(day.getDisplayName(TextStyle.SHORT, locale)) },
          )
        }
      }
      OutlinedTextField(
        value = current.label,
        onValueChange = { viewModel.edit(current.copy(label = it)) },
        label = { Text(stringResource(R.string.alarm_label)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedButton(
        onClick = {
          ringtonePicker.launch(
            Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
              .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
              .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
              .putExtra(
                RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                current.ringtone?.let(Uri::parse),
              )
          )
        }
      ) {
        Text(stringResource(R.string.alarm_ringtone))
      }
      LabeledSwitch(stringResource(R.string.alarm_vibrate), current.vibrate) {
        viewModel.edit(current.copy(vibrate = it))
      }
      LabeledSwitch(stringResource(R.string.alarm_enabled), current.enabled) {
        viewModel.edit(current.copy(enabled = it))
      }
      Button(onClick = { viewModel.save(onBack) }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.alarm_save))
      }
    }
  }
}

@Composable
private fun LabeledSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
  ListItem(
    headlineContent = { Text(label) },
    trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
  )
}

/** "Mon Tue Fri", or empty for a one-shot alarm. */
internal fun daysLabel(days: Set<DayOfWeek>, locale: java.util.Locale): String =
  DayOfWeek.entries
    .filter { it in days }
    .joinToString(" ") { it.getDisplayName(TextStyle.SHORT, locale) }
