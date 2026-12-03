package dev.pivi.widgets.feature.smarthome

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.size
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.unit.ColorProvider
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.pivi.widgets.core.common.RefreshWidgets
import dev.pivi.widgets.core.designsystem.R as DesignR
import dev.pivi.widgets.core.designsystem.SectionStateContent
import dev.pivi.widgets.core.designsystem.WidgetIcon
import dev.pivi.widgets.core.designsystem.WidgetTokens
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState

/**
 * The light toggle: a bulb, filled on a warm yellow button when on, outlined when off, crossed out
 * when the bridge cannot be reached (tap to retry). The shape changes with the state, so it is not
 * color alone.
 */
@Composable
public fun LightButton(
  state: SectionState<LightState>,
  modifier: GlanceModifier = GlanceModifier,
) {
  SectionStateContent(state, Section.Light, modifier) { light ->
    val context = LocalContext.current
    val description =
      context.getString(
        when {
          !light.available -> R.string.light_retry
          light.isOn -> R.string.light_turn_off
          else -> R.string.light_turn_on
        },
        light.name,
      )
    val on = light.isOn && light.available
    val (icon, color) =
      when {
        !light.available ->
          DesignR.drawable.ic_bulb_unavailable to GlanceTheme.colors.onSurfaceVariant
        on -> DesignR.drawable.ic_bulb_on to ColorProvider(OnBulb)
        else -> DesignR.drawable.ic_bulb_off to GlanceTheme.colors.onSurface
      }
    BulbButton(modifier, on, icon, color, description)
  }
}

@Composable
private fun BulbButton(
  modifier: GlanceModifier,
  on: Boolean,
  @DrawableRes icon: Int,
  color: ColorProvider,
  description: String,
) {
  Box(
    modifier =
      modifier
        .size(WidgetTokens.minTouch)
        .then(
          if (on) GlanceModifier.background(ColorProvider(BulbOn))
          else GlanceModifier.background(ImageProvider(DesignR.drawable.glass_pill))
        )
        .cornerRadius(WidgetTokens.minTouch / 2)
        .clickable(actionRunCallback<ToggleLightAction>())
        .semantics { contentDescription = description },
    contentAlignment = Alignment.Center,
  ) {
    WidgetIcon(icon, size = BULB, color = color)
  }
}

/*
 * A lit button is filled with warm bulb yellow, the light's own color rather than a theme role, so
 * it reads as "on" on any wallpaper; the bulb on it is a dark amber for contrast.
 */
private val BulbOn = Color(0xFFFFC83D)
private val OnBulb = Color(0xFF3D2A00)
private val BULB = 28.dp

/**
 * Switches the light from the widget: the bulb flips at once, and [ToggleLightWorker] asks the
 * bridge. The request cannot run here: a widget tap is a broadcast, and Android blocks the network
 * of an app in the background (`blocked=APP_BACKGROUND`), with a grace period after the app was in
 * use. The tap worked right after opening the app and failed once it had been idle for a while; a
 * job keeps its network.
 */
public class ToggleLightAction : ActionCallback {
  override suspend fun onAction(
    context: Context,
    glanceId: GlanceId,
    parameters: ActionParameters,
  ) {
    val entry = EntryPointAccessors.fromApplication<SmartHomeEntryPoint>(context)
    val tap = entry.lightRepository().showToggle() ?: return
    entry.refreshWidgets().refresh()
    ToggleLightWorker.enqueue(context, tap)
  }
}

/** How a widget action, which Hilt cannot inject, reaches the repository. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface SmartHomeEntryPoint {
  fun lightRepository(): LightRepository

  fun refreshWidgets(): RefreshWidgets
}
