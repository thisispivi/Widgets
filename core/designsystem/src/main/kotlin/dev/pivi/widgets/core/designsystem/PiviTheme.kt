package dev.pivi.widgets.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The app's Material 3 theme, glass edition. Colors always come from the wallpaper (dynamic color):
 * minSdk 33 guarantees it, so there is no static fallback palette to maintain. Every screen sits on
 * an aurora of those colors ([GlassBackdrop]); Material's background and surface are transparent,
 * so scaffolds and list items show it through, and [GlassCard] frosts what sits on top.
 */
@Composable
public fun PiviTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
  val context = LocalContext.current
  val scheme = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
  val glass =
    GlassColors(
      fill = scheme.surfaceContainer.copy(alpha = if (darkTheme) DARK_FILL else LIGHT_FILL),
      rim =
        listOf(
          Color.White.copy(alpha = if (darkTheme) DARK_RIM_LIT else LIGHT_RIM_LIT),
          Color.White.copy(alpha = if (darkTheme) DARK_RIM_SHADE else LIGHT_RIM_SHADE),
        ),
      base = scheme.surfaceContainerLowest,
      glows =
        listOf(
          scheme.primary.copy(alpha = PRIMARY_GLOW),
          scheme.tertiary.copy(alpha = TERTIARY_GLOW),
          scheme.secondary.copy(alpha = SECONDARY_GLOW),
        ),
    )
  MaterialTheme(
    colorScheme = scheme.copy(background = Color.Transparent, surface = Color.Transparent),
    typography = PiviTypography,
    shapes = PiviShapes,
  ) {
    /*
     * Text and icons default to on-surface: with the surface transparent, no Surface sets a content
     * color, and Compose's fallback is black, unreadable on the dark glass.
     */
    CompositionLocalProvider(
      LocalGlassColors provides glass,
      LocalContentColor provides scheme.onSurface,
    ) {
      GlassBackdrop(Modifier.fillMaxSize()) { content() }
    }
  }
}

/*
 * The system font (One UI's on the phone) with a firmer hierarchy: large headings bold and a touch
 * tighter, labels semibold, so the screens read at a glance over the glass.
 */
private val Base = Typography()
private val PiviTypography =
  Base.copy(
    displaySmall = Base.displaySmall.tight(FontWeight.Bold, -1),
    headlineLarge = Base.headlineLarge.tight(FontWeight.Bold, -1),
    headlineSmall = Base.headlineSmall.tight(FontWeight.SemiBold, 0),
    titleLarge = Base.titleLarge.tight(FontWeight.SemiBold, 0),
    titleMedium = Base.titleMedium.tight(FontWeight.SemiBold, 0),
    labelLarge = Base.labelLarge.tight(FontWeight.SemiBold, 0),
  )

private fun TextStyle.tight(weight: FontWeight, spacing: Int) =
  copy(fontWeight = weight, letterSpacing = (spacing * TRACKING).sp)

/* Rounder than Material's defaults, to match the 28dp glass cards and the launcher's widgets. */
private val PiviShapes =
  Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
  )

private const val TRACKING = 0.5f
private const val LIGHT_FILL = 0.62f
private const val DARK_FILL = 0.5f
private const val LIGHT_RIM_LIT = 0.85f
private const val LIGHT_RIM_SHADE = 0.2f
private const val DARK_RIM_LIT = 0.24f
private const val DARK_RIM_SHADE = 0.04f
private const val PRIMARY_GLOW = 0.5f
private const val TERTIARY_GLOW = 0.42f
private const val SECONDARY_GLOW = 0.3f
