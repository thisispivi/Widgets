package dev.pivi.widgets.core.designsystem

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The glass the app's screens are made of, from the wallpaper's colors.
 *
 * @property fill a card's tint: a surface container, half see-through.
 * @property rim the card's edge, light at the top left and fading towards the bottom right, as if
 *   lit from above.
 * @property base the color under the aurora, the darkest (or lightest) container.
 * @property glows the soft color fields the cards blur over.
 */
@Immutable
public data class GlassColors(
  val fill: Color,
  val rim: List<Color>,
  val base: Color,
  val glows: List<Color>,
)

/** The glass colors of the current [PiviTheme]. */
public val LocalGlassColors: ProvidableCompositionLocal<GlassColors> = staticCompositionLocalOf {
  GlassColors(
    Color.Transparent,
    listOf(Color.Transparent, Color.Transparent),
    Color.Black,
    emptyList(),
  )
}

/**
 * The aurora behind every screen: three large blurred color fields over the base, fading into it
 * towards the bottom so lists stay readable. Blur needs Android 12, which minSdk 33 covers; the
 * fields do not move, so the cost is one layer drawn once.
 */
@Composable
public fun GlassBackdrop(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
  val glass = LocalGlassColors.current
  BoxWithConstraints(modifier = modifier.background(glass.base)) {
    glass.glows.zip(Fields).forEach { (color, field) ->
      Box(
        Modifier.offset(x = maxWidth * field.x, y = maxHeight * field.y)
          .size(maxWidth * field.size)
          .blur(GLOW_BLUR, BlurredEdgeTreatment.Unbounded)
          .background(color, CircleShape)
      )
    }
    Box(
      Modifier.fillMaxSize()
        .background(
          Brush.verticalGradient(
            0f to Color.Transparent,
            FADE_START to Color.Transparent,
            1f to glass.base.copy(alpha = FADE_ALPHA),
          )
        )
    )
    content()
  }
}

/**
 * A frosted card: the glass tint, a lit rim and large corners. Tappable when [onClick] is set, and
 * then it gives under the finger a little, so a press is felt before anything opens.
 */
@Composable
public fun GlassCard(
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  contentPadding: Dp = 20.dp,
  content: @Composable ColumnScope.() -> Unit,
) {
  val glass = LocalGlassColors.current
  val shape = RoundedCornerShape(CARD_CORNER)
  val border = BorderStroke(1.dp, Brush.linearGradient(glass.rim))
  val inner: @Composable () -> Unit = {
    /* A card that gains or loses a row grows smoothly instead of jumping. */
    Column(Modifier.animateContentSize().padding(contentPadding), content = content)
  }
  if (onClick != null) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) PRESSED_SCALE else 1f, label = "press")
    Surface(
      onClick = onClick,
      modifier =
        modifier.graphicsLayer {
          scaleX = scale
          scaleY = scale
        },
      shape = shape,
      color = glass.fill,
      contentColor = MaterialTheme.colorScheme.onSurface,
      border = border,
      interactionSource = interaction,
      content = inner,
    )
  } else {
    Surface(
      modifier = modifier,
      shape = shape,
      color = glass.fill,
      contentColor = MaterialTheme.colorScheme.onSurface,
      border = border,
      content = inner,
    )
  }
}

/* Where each color field sits and how big it is, as fractions of the screen. */
private data class Field(val x: Float, val y: Float, val size: Float)

private val Fields =
  listOf(Field(-0.35f, -0.15f, 1.2f), Field(0.45f, 0.25f, 1.0f), Field(-0.2f, 0.62f, 0.95f))

private val GLOW_BLUR = 110.dp
private val CARD_CORNER = 28.dp
private const val PRESSED_SCALE = 0.97f
private const val FADE_START = 0.55f
private const val FADE_ALPHA = 0.75f
