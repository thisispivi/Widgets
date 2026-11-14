package dev.pivi.widgets.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * The app's Material 3 theme, glass edition. Colors always come from the wallpaper (dynamic color):
 * minSdk 33 guarantees it, so there is no static fallback palette to maintain. Every screen sits on
 * a blurred gradient of those colors; Material's background and surface are transparent, so
 * scaffolds, top bars and list items show it through, and [GlassCard] frosts what sits on top.
 */
@Composable
public fun PiviTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
  val context = LocalContext.current
  val scheme = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
  val glass =
    GlassColors(
      fill = scheme.surface.copy(alpha = if (darkTheme) DARK_FILL else LIGHT_FILL),
      rim = Color.White.copy(alpha = if (darkTheme) DARK_RIM else LIGHT_RIM),
      backdrop = listOf(scheme.primaryContainer, scheme.surface, scheme.tertiaryContainer),
      glows =
        listOf(scheme.primary, scheme.tertiary, scheme.secondary).map {
          it.copy(alpha = GLOW_ALPHA)
        },
    )
  MaterialTheme(
    colorScheme = scheme.copy(background = Color.Transparent, surface = Color.Transparent)
  ) {
    CompositionLocalProvider(LocalGlassColors provides glass) {
      GlassBackdrop(Modifier.fillMaxSize()) { content() }
    }
  }
}

private const val LIGHT_FILL = 0.55f
private const val DARK_FILL = 0.45f
private const val LIGHT_RIM = 0.6f
private const val DARK_RIM = 0.14f
private const val GLOW_ALPHA = 0.35f
