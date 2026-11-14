package dev.pivi.widgets.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The glass the app's screens are made of, from the wallpaper's colors.
 *
 * @property fill a card's tint: the scheme's surface, mostly see-through.
 * @property rim the light hairline around a card that sells the glass.
 * @property backdrop the colors of the gradient behind every screen, top to bottom.
 * @property glows the soft color blobs the cards blur over.
 */
@Immutable
public data class GlassColors(
  val fill: Color,
  val rim: Color,
  val backdrop: List<Color>,
  val glows: List<Color>,
)

/** The glass colors of the current [PiviTheme]. */
public val LocalGlassColors: ProvidableCompositionLocal<GlassColors> = staticCompositionLocalOf {
  GlassColors(Color.Transparent, Color.Transparent, listOf(Color.Black, Color.Black), emptyList())
}

/**
 * The gradient and blurred blobs behind every screen. Blur needs Android 12, which minSdk 33
 * covers; the blobs are drawn once and do not move, so the cost is one layer.
 */
@Composable
public fun GlassBackdrop(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
  val glass = LocalGlassColors.current
  BoxWithConstraints(modifier = modifier.background(Brush.verticalGradient(glass.backdrop))) {
    glass.glows.zip(Spots).forEach { (color, spot) ->
      Box(
        Modifier.offset(x = maxWidth * spot.x, y = maxHeight * spot.y)
          .size(maxWidth * spot.size)
          .blur(GLOW_BLUR, BlurredEdgeTreatment.Unbounded)
          .background(color, CircleShape)
      )
    }
    content()
  }
}

/**
 * A frosted card: the glass tint, a light rim and large corners. Tappable when [onClick] is set.
 */
@Composable
public fun GlassCard(
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  contentPadding: Dp = 16.dp,
  content: @Composable ColumnScope.() -> Unit,
) {
  val glass = LocalGlassColors.current
  val shape = RoundedCornerShape(CARD_CORNER)
  val border = BorderStroke(1.dp, glass.rim)
  val inner: @Composable () -> Unit = {
    Column(Modifier.padding(contentPadding), content = content)
  }
  if (onClick != null) {
    Surface(
      onClick = onClick,
      modifier = modifier,
      shape = shape,
      color = glass.fill,
      border = border,
      content = inner,
    )
  } else {
    Surface(
      modifier = modifier,
      shape = shape,
      color = glass.fill,
      border = border,
      content = inner,
    )
  }
}

/* Where each glow sits and how big it is, as fractions of the screen. */
private data class Spot(val x: Float, val y: Float, val size: Float)

private val Spots =
  listOf(Spot(-0.2f, -0.05f, 0.9f), Spot(0.55f, 0.35f, 0.8f), Spot(0.0f, 0.75f, 0.7f))

private val GLOW_BLUR = 90.dp
private val CARD_CORNER = 28.dp
