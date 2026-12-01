package dev.pivi.widgets.core.designsystem

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.TextUnit
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider

/** Light and dark for one widget: the phone's setting, or always one of them. */
public enum class WidgetTheme {
  System,
  Light,
  Dark,
}

/** The families RemoteViews can draw; any other font would have to ship as an image. */
public enum class WidgetFont {
  Default,
  Serif,
  Monospace,
}

/** The widget panel's corners. */
public enum class WidgetCorners {
  System,
  Small,
  None,
}

/** The blocks a widget can leave out. A widget ignores the parts it does not have. */
public enum class WidgetPart {
  Clock,
  Weather,
  Health,
  Light,
  Calendar,
}

/**
 * How one placed widget looks, set on its configuration screen. It lives in that widget's Glance
 * state, so two copies of the same widget can look different.
 *
 * @property accent ARGB of the color that replaces the wallpaper's primary (today, the rain drop,
 *   and the loading bar unless [loadingColor] is set); `null` keeps the wallpaper's.
 * @property loadingColor ARGB of the loading bar and spinner; `null` draws them in the accent.
 * @property backgroundOpacity the panel's opacity in percent; 0 leaves only the cards.
 * @property textScale every text size in percent of its default.
 * @property eventsPerDay calendar lines per day before the "+n more" line.
 */
public data class WidgetStyle(
  val theme: WidgetTheme = WidgetTheme.System,
  val accent: Int? = null,
  val loadingColor: Int? = null,
  val backgroundOpacity: Int = DEFAULT_OPACITY,
  val textScale: Int = DEFAULT_TEXT_SCALE,
  val font: WidgetFont = WidgetFont.Default,
  val corners: WidgetCorners = WidgetCorners.System,
  val parts: Set<WidgetPart> = WidgetPart.entries.toSet(),
  val eventsPerDay: Int = DEFAULT_EVENTS_PER_DAY,
) {
  /** Whether [part] is shown. */
  public fun shows(part: WidgetPart): Boolean = part in parts

  /**
   * The calendar lines a day cell draws: [eventsPerDay] at the default text size, fewer as the text
   * grows. Bigger text costs twice: each line is taller, and the header above the grid grows too,
   * so the week rows shrink; the count falls with the square of the scale. On the phone 4 lines fit
   * at 100 %, 3 at 115 % and 2 at 130 %.
   */
  public val eventLines: Int
    get() =
      (eventsPerDay * DEFAULT_TEXT_SCALE * DEFAULT_TEXT_SCALE / (textScale * textScale)).coerceIn(
        1,
        eventsPerDay,
      )

  /** The choices the configuration screen offers. */
  public companion object {
    /** The panel's opacity before any change: frosted, mostly see-through. */
    public const val DEFAULT_OPACITY: Int = 42

    /** 100 %: the sizes in [WidgetTokens]. */
    public const val DEFAULT_TEXT_SCALE: Int = 100

    /** As many lines as a 6x6 week row holds. */
    public const val DEFAULT_EVENTS_PER_DAY: Int = 4

    /** Text sizes offered, in percent. */
    public val TextScales: List<Int> = listOf(85, 100, 115, 130)

    /** Calendar lines per day offered. */
    public val EventsPerDay: List<Int> = listOf(1, 2, 3, 4)

    /*
     * Accents the owner can pick instead of the wallpaper's. They are user data, not theme roles,
     * so they are values here: Material's 500 tones, readable on light and dark glass.
     */
    /** The accent palette, as ARGB. */
    @Suppress("MagicNumber")
    public val Accents: List<Int> =
      listOf(
          0xFF2196F3,
          0xFF009688,
          0xFF4CAF50,
          0xFFFFC107,
          0xFFFF5722,
          0xFFE91E63,
          0xFF9C27B0,
          0xFF607D8B,
        )
        .map { it.toInt() }
  }
}

/** The style of the widget being composed; the default outside [WidgetStyleTheme]. */
public val LocalWidgetStyle: ProvidableCompositionLocal<WidgetStyle> = staticCompositionLocalOf {
  WidgetStyle()
}

/**
 * Applies [style] to [content]: its theme and accent through [GlanceTheme], the rest through
 * [LocalWidgetStyle]. The unchanged style keeps Glance's own dynamic colors, which follow a new
 * wallpaper without a redraw; a custom one bakes the wallpaper's colors in at render time.
 */
@Composable
public fun WidgetStyleTheme(style: WidgetStyle, content: @Composable () -> Unit) {
  val context = LocalContext.current
  CompositionLocalProvider(LocalWidgetStyle provides style) {
    if (style.theme == WidgetTheme.System && style.accent == null) {
      GlanceTheme(content = content)
    } else {
      GlanceTheme(colors = style.colors(context), content = content)
    }
  }
}

/** The loading bar's and spinner's color: the style's own, or the accent. */
@Composable
public fun widgetLoadingColor(): ColorProvider =
  LocalWidgetStyle.current.loadingColor?.let { ColorProvider(Color(it)) }
    ?: GlanceTheme.colors.primary

/**
 * A text style at [size] scaled by the widget's text size, in its font. Every widget text goes
 * through here, so the text-size and font settings reach all of them.
 */
@Composable
public fun widgetTextStyle(
  size: TextUnit,
  color: ColorProvider = GlanceTheme.colors.onSurface,
  fontWeight: FontWeight? = null,
  textAlign: TextAlign? = null,
): TextStyle {
  val style = LocalWidgetStyle.current
  return TextStyle(
    color = color,
    fontSize = size * (style.textScale / PERCENT),
    fontWeight = fontWeight,
    textAlign = textAlign,
    fontFamily =
      when (style.font) {
        WidgetFont.Default -> null
        WidgetFont.Serif -> FontFamily.Serif
        WidgetFont.Monospace -> FontFamily.Monospace
      },
  )
}

/** The style stored in a widget's Glance state; anything missing or unknown is the default. */
public fun Preferences.widgetStyle(): WidgetStyle {
  val defaults = WidgetStyle()
  return WidgetStyle(
    theme = enumOrNull<WidgetTheme>(this[ThemeKey]) ?: defaults.theme,
    accent = this[AccentKey],
    loadingColor = this[LoadingKey],
    backgroundOpacity =
      this[OpacityKey]?.coerceIn(0, PERCENT.toInt()) ?: defaults.backgroundOpacity,
    textScale = this[TextScaleKey] ?: defaults.textScale,
    font = enumOrNull<WidgetFont>(this[FontKey]) ?: defaults.font,
    corners = enumOrNull<WidgetCorners>(this[CornersKey]) ?: defaults.corners,
    parts =
      this[PartsKey]?.mapNotNullTo(mutableSetOf()) { enumOrNull<WidgetPart>(it) } ?: defaults.parts,
    eventsPerDay = this[EventsKey] ?: defaults.eventsPerDay,
  )
}

/** Stores [style] in a widget's Glance state. */
public fun MutablePreferences.setWidgetStyle(style: WidgetStyle) {
  this[ThemeKey] = style.theme.name
  if (style.accent == null) remove(AccentKey) else this[AccentKey] = style.accent
  if (style.loadingColor == null) remove(LoadingKey) else this[LoadingKey] = style.loadingColor
  this[OpacityKey] = style.backgroundOpacity
  this[TextScaleKey] = style.textScale
  this[FontKey] = style.font.name
  this[CornersKey] = style.corners.name
  this[PartsKey] = style.parts.mapTo(mutableSetOf()) { it.name }
  this[EventsKey] = style.eventsPerDay
}

private inline fun <reified T : Enum<T>> enumOrNull(name: String?): T? =
  enumValues<T>().firstOrNull { it.name == name }

/* The return type is left to inference: Glance's ColorProviders class and glance-material3's
 * factory function share the name. */
private fun WidgetStyle.colors(context: Context) =
  wallpaperColorScheme(context, dark = false).accented(accent).let { light ->
    val dark = wallpaperColorScheme(context, dark = true).accented(accent)
    when (theme) {
      WidgetTheme.System -> ColorProviders(light = light, dark = dark)
      WidgetTheme.Light -> ColorProviders(light = light, dark = light)
      WidgetTheme.Dark -> ColorProviders(light = dark, dark = dark)
    }
  }

private fun ColorScheme.accented(accent: Int?): ColorScheme {
  if (accent == null) return this
  val color = Color(accent)
  return copy(
    primary = color,
    onPrimary = if (color.luminance() > HALF) Color.Black else Color.White,
  )
}

private const val PERCENT = 100f
private const val HALF = 0.5f
private val ThemeKey = stringPreferencesKey("style_theme")
private val AccentKey = intPreferencesKey("style_accent")
private val LoadingKey = intPreferencesKey("style_loading_color")
private val OpacityKey = intPreferencesKey("style_opacity")
private val TextScaleKey = intPreferencesKey("style_text_scale")
private val FontKey = stringPreferencesKey("style_font")
private val CornersKey = stringPreferencesKey("style_corners")
private val PartsKey = stringSetPreferencesKey("style_parts")
private val EventsKey = intPreferencesKey("style_events_per_day")
