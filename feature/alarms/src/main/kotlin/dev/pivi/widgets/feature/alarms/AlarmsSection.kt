package dev.pivi.widgets.feature.alarms

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.core.net.toUri
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.Switch
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.Text
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.pivi.widgets.core.common.RefreshWidgets
import dev.pivi.widgets.core.designsystem.IconText
import dev.pivi.widgets.core.designsystem.SectionCard
import dev.pivi.widgets.core.designsystem.SectionStateContent
import dev.pivi.widgets.core.designsystem.bodyStyle
import dev.pivi.widgets.core.designsystem.captionStyle
import dev.pivi.widgets.core.model.DeepLinks
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Up to three alarms: tapping a time opens its editor, the switch turns it on or off without
 * opening the app.
 */
@Composable
public fun AlarmsSection(
  state: SectionState<List<AlarmSlot>>,
  modifier: GlanceModifier = GlanceModifier,
) {
  SectionStateContent(state, Section.Alarms, modifier) { slots ->
    val context = LocalContext.current
    SectionCard(modifier = modifier) {
      if (slots.isEmpty()) {
        Text(
          text = context.getString(R.string.alarm_widget_empty),
          style = captionStyle(),
          modifier = GlanceModifier.clickable(actionStartActivity(open(context, DeepLinks.ALARMS))),
        )
      } else {
        Column(modifier = GlanceModifier.fillMaxWidth()) {
          slots.forEach { AlarmRow(it.alarm) }
        }
      }
    }
  }
}

@Composable
private fun AlarmRow(alarm: Alarm) {
  val context = LocalContext.current
  val time = alarm.time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
  val edit = context.getString(R.string.alarm_widget_edit, time)
  val toggle =
    context.getString(
      if (alarm.enabled) R.string.alarm_widget_turn_off else R.string.alarm_widget_turn_on,
      time,
    )
  Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    IconText(
      icon = "⏰",
      text = time,
      style = bodyStyle(bold = alarm.enabled),
      modifier =
        GlanceModifier.clickable(
            actionStartActivity(open(context, DeepLinks.alarmEditor(alarm.id)))
          )
          .semantics { contentDescription = edit },
    )
    Spacer(GlanceModifier.defaultWeight())
    Switch(
      checked = alarm.enabled,
      onCheckedChange =
        actionRunCallback<ToggleAlarmAction>(actionParametersOf(AlarmId to alarm.id)),
      modifier = GlanceModifier.semantics { contentDescription = toggle },
    )
  }
}

private fun open(context: Context, link: String): Intent =
  Intent(Intent.ACTION_VIEW, link.toUri())
    .setPackage(context.packageName)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

private val AlarmId = ActionParameters.Key<Long>("alarm_id")

/** Flips one alarm from the widget, reschedules it, and redraws. */
public class ToggleAlarmAction : ActionCallback {
  override suspend fun onAction(
    context: Context,
    glanceId: GlanceId,
    parameters: ActionParameters,
  ) {
    val id = parameters[AlarmId] ?: return
    val entry = EntryPointAccessors.fromApplication<AlarmsEntryPoint>(context)
    val alarm = entry.alarmRepository().get(id) ?: return
    entry.alarmRepository().setEnabled(id, !alarm.enabled)
    entry.refreshWidgets().refresh()
  }
}

/** How a widget action, which Hilt cannot inject, reaches the repository. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface AlarmsEntryPoint {
  fun alarmRepository(): AlarmRepository

  fun refreshWidgets(): RefreshWidgets
}
