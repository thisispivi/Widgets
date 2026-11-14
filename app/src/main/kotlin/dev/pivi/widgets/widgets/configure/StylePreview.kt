package dev.pivi.widgets.widgets.configure

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.pivi.widgets.R
import dev.pivi.widgets.core.designsystem.WidgetCorners
import dev.pivi.widgets.core.designsystem.WidgetFont
import dev.pivi.widgets.core.designsystem.WidgetStyle
import dev.pivi.widgets.core.designsystem.WidgetTheme

/**
 * A Compose stand-in for the widget panel: the real widget is RemoteViews and cannot be drawn here,
 * but opacity, corners, accent, theme, font and size read the same.
 */
@Composable
internal fun StylePreview(style: WidgetStyle, modifier: Modifier = Modifier) {
  val scheme = MaterialTheme.colorScheme
  val dark =
    when (style.theme) {
      WidgetTheme.System -> scheme.surface.isDark()
      WidgetTheme.Light -> false
      WidgetTheme.Dark -> true
    }
  val panel = (if (dark) scheme.inverseSurface else scheme.surface).copy(alpha = style.opacity())
  val text = if (dark) scheme.inverseOnSurface else scheme.onSurface
  val accent = style.accent?.let(::Color) ?: scheme.primary
  val shape =
    when (style.corners) {
      WidgetCorners.System -> RoundedCornerShape(24.dp)
      WidgetCorners.Small -> RoundedCornerShape(8.dp)
      WidgetCorners.None -> RoundedCornerShape(0.dp)
    }
  val family =
    when (style.font) {
      WidgetFont.Default -> FontFamily.Default
      WidgetFont.Serif -> FontFamily.Serif
      WidgetFont.Monospace -> FontFamily.Monospace
    }
  val scale = style.textScale / PERCENT
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(PREVIEW_HEIGHT.dp)
        .background(scheme.primaryContainer, RoundedCornerShape(16.dp))
        .padding(16.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().background(panel, shape).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        "12:30",
        color = text,
        fontFamily = family,
        style = MaterialTheme.typography.displaySmall.scaled(scale),
      )
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(24.dp * scale).background(accent, CircleShape))
        Text(
          stringResource(R.string.configure_preview_today),
          color = text,
          fontFamily = family,
          fontWeight = FontWeight.Medium,
          style = MaterialTheme.typography.bodyLarge.scaled(scale),
          modifier = Modifier.padding(start = 8.dp),
        )
      }
    }
  }
}

private fun Color.isDark(): Boolean = luminance() < HALF

private fun WidgetStyle.opacity(): Float = backgroundOpacity / PERCENT

private fun TextStyle.scaled(scale: Float) =
  copy(fontSize = fontSize * scale, lineHeight = lineHeight * scale)

private const val PERCENT = 100f
private const val HALF = 0.5f
private const val PREVIEW_HEIGHT = 168
