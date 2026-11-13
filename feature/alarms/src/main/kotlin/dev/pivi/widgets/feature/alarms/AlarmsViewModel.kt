package dev.pivi.widgets.feature.alarms

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pivi.widgets.core.common.RefreshWidgets
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The alarm list and editor; every change redraws the widget. */
@HiltViewModel
internal class AlarmsViewModel
@Inject
constructor(private val repository: AlarmRepository, private val refreshWidgets: RefreshWidgets) :
  ViewModel() {
  val alarms: StateFlow<List<Alarm>> =
    repository.alarms.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
      emptyList(),
    )

  private val _editing = MutableStateFlow<Alarm?>(null)
  val editing: StateFlow<Alarm?> = _editing.asStateFlow()

  fun load(id: Long) {
    viewModelScope.launch {
      _editing.value = if (id == 0L) Alarm() else repository.get(id) ?: Alarm()
    }
  }

  fun edit(alarm: Alarm) {
    _editing.value = alarm
  }

  fun setEnabled(alarm: Alarm, enabled: Boolean) = write {
    repository.setEnabled(alarm.id, enabled)
  }

  fun save(onDone: () -> Unit) {
    val alarm = _editing.value ?: return
    write {
      repository.save(alarm)
      onDone()
    }
  }

  fun delete(onDone: () -> Unit) {
    val alarm = _editing.value ?: return
    write {
      if (alarm.id != 0L) repository.delete(alarm.id)
      onDone()
    }
  }

  private fun write(block: suspend () -> Unit) {
    viewModelScope.launch {
      block()
      refreshWidgets.refresh()
    }
  }

  private companion object {
    const val STOP_TIMEOUT_MS = 5_000L
  }
}
