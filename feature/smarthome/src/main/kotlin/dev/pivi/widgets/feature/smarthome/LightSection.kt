package dev.pivi.widgets.feature.smarthome

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.pivi.widgets.core.common.RefreshWidgets
import dev.pivi.widgets.core.designsystem.R as DesignR
import dev.pivi.widgets.core.designsystem.SectionStateContent
import dev.pivi.widgets.core.designsystem.ToggleChip
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState

/** The light toggle in the header: on, off, or unavailable (tap to retry). */
@Composable
public fun LightButton(state: SectionState<LightState>, modifier: GlanceModifier = GlanceModifier) {
  SectionStateContent(state, Section.Light, modifier) { light ->
    val context = LocalContext.current
    val label =
      when {
        !light.available -> context.getString(R.string.light_unavailable, light.name)
        light.isOn -> context.getString(R.string.light_on, light.name)
        else -> context.getString(R.string.light_off, light.name)
      }
    val description =
      context.getString(
        if (light.isOn) R.string.light_turn_off else R.string.light_turn_on,
        light.name,
      )
    ToggleChip(
      label = label,
      checked = light.isOn && light.available,
      onClick = actionRunCallback<ToggleLightAction>(),
      contentDescription = description,
      modifier = modifier,
      icon = DesignR.drawable.ic_light_bulb,
    )
  }
}

/** Switches the light from the widget: redraw at once, then again with the light's answer. */
public class ToggleLightAction : ActionCallback {
  override suspend fun onAction(
    context: Context,
    glanceId: GlanceId,
    parameters: ActionParameters,
  ) {
    val entry = EntryPointAccessors.fromApplication<SmartHomeEntryPoint>(context)
    entry.lightRepository().toggle(onOptimistic = { entry.refreshWidgets().refresh() })
    entry.refreshWidgets().refresh()
  }
}

/** How a widget action, which Hilt cannot inject, reaches the repository. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface SmartHomeEntryPoint {
  fun lightRepository(): LightRepository

  fun refreshWidgets(): RefreshWidgets
}
