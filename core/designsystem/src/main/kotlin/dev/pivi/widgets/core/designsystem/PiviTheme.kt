package dev.pivi.widgets.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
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
  val dynamic = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
  val scheme = dynamic.oneAccent()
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
          scheme.primaryContainer.copy(alpha = CONTAINER_GLOW),
          scheme.primary.copy(alpha = FAINT_GLOW),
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
 * One accent across the app: the wallpaper's primary. Material's secondary and tertiary roles are
 * other hues of the wallpaper, so buttons, chips, glows and states came out in two or three colors
 * that did not read as one theme; they now take the primary's.
 */
private fun ColorScheme.oneAccent(): ColorScheme =
  copy(
    secondary = primary,
    onSecondary = onPrimary,
    secondaryContainer = primaryContainer,
    onSecondaryContainer = onPrimaryContainer,
    tertiary = primary,
    onTertiary = onPrimary,
    tertiaryContainer = primaryContainer,
    onTertiaryContainer = onPrimaryContainer,
  )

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
private const val PRIMARY_GLOW = 0.45f
private const val CONTAINER_GLOW = 0.5f
private const val FAINT_GLOW = 0.2f
