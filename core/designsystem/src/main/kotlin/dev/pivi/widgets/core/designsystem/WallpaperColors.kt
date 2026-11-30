package dev.pivi.widgets.core.designsystem

import android.content.Context
import androidx.annotation.ColorRes
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * The wallpaper's color scheme with its accents (primary, secondary, tertiary) read from the
 * `system_accent1..3` palettes, the ones Glance's own dynamic colors and the launcher use. On
 * Android 14+ Compose reads the newer `system_primary_dark`-style roles instead, and One UI leaves
 * those at a default blue when a preset palette is picked, so the app came out blue next to a
 * salmon widget. Neutrals keep Compose's roles: they carry the surface containers the palettes
 * lack.
 */
internal fun wallpaperColorScheme(context: Context, dark: Boolean): ColorScheme {
  fun color(@ColorRes id: Int) = Color(context.getColor(id))
  return if (dark) {
    dynamicDarkColorScheme(context)
      .copy(
        primary = color(android.R.color.system_accent1_200),
        onPrimary = color(android.R.color.system_accent1_800),
        primaryContainer = color(android.R.color.system_accent1_700),
        onPrimaryContainer = color(android.R.color.system_accent1_100),
        inversePrimary = color(android.R.color.system_accent1_600),
        surfaceTint = color(android.R.color.system_accent1_200),
        secondary = color(android.R.color.system_accent2_200),
        onSecondary = color(android.R.color.system_accent2_800),
        secondaryContainer = color(android.R.color.system_accent2_700),
        onSecondaryContainer = color(android.R.color.system_accent2_100),
        tertiary = color(android.R.color.system_accent3_200),
        onTertiary = color(android.R.color.system_accent3_800),
        tertiaryContainer = color(android.R.color.system_accent3_700),
        onTertiaryContainer = color(android.R.color.system_accent3_100),
      )
  } else {
    dynamicLightColorScheme(context)
      .copy(
        primary = color(android.R.color.system_accent1_600),
        onPrimary = color(android.R.color.system_accent1_0),
        primaryContainer = color(android.R.color.system_accent1_100),
        onPrimaryContainer = color(android.R.color.system_accent1_900),
        inversePrimary = color(android.R.color.system_accent1_200),
        surfaceTint = color(android.R.color.system_accent1_600),
        secondary = color(android.R.color.system_accent2_600),
        onSecondary = color(android.R.color.system_accent2_0),
        secondaryContainer = color(android.R.color.system_accent2_100),
        onSecondaryContainer = color(android.R.color.system_accent2_900),
        tertiary = color(android.R.color.system_accent3_600),
        onTertiary = color(android.R.color.system_accent3_0),
        tertiaryContainer = color(android.R.color.system_accent3_100),
        onTertiaryContainer = color(android.R.color.system_accent3_900),
      )
  }
}
