package dev.pivi.widgets.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.appwidget.CircularProgressIndicator
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics

/**
 * The frosted-glass panel the whole widget sits on: the wallpaper's neutral at the widget's
 * opacity, light or dark as its theme says, with its corners. RemoteViews cannot blur what is
 * behind a widget, so translucency carries the effect.
 */
@Composable
public fun GlanceModifier.glassBackground(): GlanceModifier {
  val style = LocalWidgetStyle.current
  val context = LocalContext.current
  val alpha = style.backgroundOpacity / PERCENT
  val light = Color(context.getColor(android.R.color.system_neutral1_10)).copy(alpha = alpha)
  val dark = Color(context.getColor(android.R.color.system_neutral1_900)).copy(alpha = alpha)
  val fill =
    when (style.theme) {
      WidgetTheme.System -> ColorProvider(day = light, night = dark)
      WidgetTheme.Light -> ColorProvider(day = light, night = light)
      WidgetTheme.Dark -> ColorProvider(day = dark, night = dark)
    }
  return when (style.corners) {
    WidgetCorners.System ->
      background(fill).cornerRadius(android.R.dimen.system_app_widget_background_radius)
    WidgetCorners.Small -> background(fill).cornerRadius(SMALL_CORNER)
    WidgetCorners.None -> background(fill)
  }
}

private const val PERCENT = 100f
private val SMALL_CORNER = 8.dp

/**
 * A spinner on a glass card: the first read, or a calendar page that is still loading. It takes the
 * size [modifier] gives it and centers the spinner there, so it fills the calendar's slot but stays
 * small in the header.
 */
@Composable
public fun Loading(modifier: GlanceModifier = GlanceModifier) {
  val description = LocalContext.current.getString(R.string.widget_loading)
  Box(
    modifier =
      modifier
        .background(ImageProvider(R.drawable.glass_card))
        .cornerRadius(CARD_RADIUS)
        .semantics { contentDescription = description }
        .padding(WidgetTokens.gap),
    contentAlignment = Alignment.Center,
  ) {
    CircularProgressIndicator(
      modifier = GlanceModifier.size(WidgetTokens.displayIcon),
      color = GlanceTheme.colors.primary,
    )
  }
}
