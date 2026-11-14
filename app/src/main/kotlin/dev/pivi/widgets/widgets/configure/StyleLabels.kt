package dev.pivi.widgets.widgets.configure

import dev.pivi.widgets.R
import dev.pivi.widgets.core.designsystem.WidgetCorners
import dev.pivi.widgets.core.designsystem.WidgetFont
import dev.pivi.widgets.core.designsystem.WidgetPart
import dev.pivi.widgets.core.designsystem.WidgetTheme

/* The words the configuration screen shows for each style option. */

/** The theme option's label. */
internal fun WidgetTheme.label(): Int =
  when (this) {
    WidgetTheme.System -> R.string.configure_theme_system
    WidgetTheme.Light -> R.string.configure_theme_light
    WidgetTheme.Dark -> R.string.configure_theme_dark
  }

/** The font option's label. */
internal fun WidgetFont.label(): Int =
  when (this) {
    WidgetFont.Default -> R.string.configure_font_default
    WidgetFont.Serif -> R.string.configure_font_serif
    WidgetFont.Monospace -> R.string.configure_font_monospace
  }

/** The corners option's label. */
internal fun WidgetCorners.label(): Int =
  when (this) {
    WidgetCorners.System -> R.string.configure_corners_system
    WidgetCorners.Small -> R.string.configure_corners_small
    WidgetCorners.None -> R.string.configure_corners_none
  }

/** The part's name in the "Show" list. */
internal fun WidgetPart.label(): Int =
  when (this) {
    WidgetPart.Clock -> R.string.configure_part_clock
    WidgetPart.Weather -> R.string.section_weather
    WidgetPart.Health -> R.string.section_health
    WidgetPart.Light -> R.string.section_light
    WidgetPart.Calendar -> R.string.section_calendar
  }
