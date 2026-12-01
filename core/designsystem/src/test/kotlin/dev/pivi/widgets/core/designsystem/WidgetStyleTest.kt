package dev.pivi.widgets.core.designsystem

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class WidgetStyleTest {
  @Test
  fun `a widget without a stored style looks as it always did`() {
    assertEquals(WidgetStyle(), emptyPreferences().widgetStyle())
  }

  @Test
  fun `every option survives a round trip through Glance state`() {
    val style =
      WidgetStyle(
        theme = WidgetTheme.Dark,
        accent = WidgetStyle.Accents[2],
        loadingColor = WidgetStyle.Accents[5],
        backgroundOpacity = 75,
        textScale = 115,
        font = WidgetFont.Monospace,
        corners = WidgetCorners.None,
        parts = setOf(WidgetPart.Calendar, WidgetPart.Clock),
        eventsPerDay = 2,
      )
    val prefs = mutablePreferencesOf().apply { setWidgetStyle(style) }
    assertEquals(style, prefs.widgetStyle())
    assertFalse(prefs.widgetStyle().shows(WidgetPart.Health))

    /* Back to the wallpaper's accent removes the stored one. */
    prefs.setWidgetStyle(style.copy(accent = null, loadingColor = null))
    assertEquals(null, prefs.widgetStyle().accent)
    assertEquals(null, prefs.widgetStyle().loadingColor)
  }

  @Test
  fun `bigger text draws fewer event lines, never none`() {
    assertEquals(4, WidgetStyle(textScale = 100).eventLines)
    assertEquals(4, WidgetStyle(textScale = 85).eventLines)
    assertEquals(3, WidgetStyle(textScale = 115).eventLines)
    assertEquals(2, WidgetStyle(textScale = 130).eventLines)
    assertEquals(1, WidgetStyle(textScale = 130, eventsPerDay = 1).eventLines)
  }

  @Test
  fun `a value from a newer build or out of range falls back`() {
    val prefs =
      mutablePreferencesOf(
        stringPreferencesKey("style_theme") to "Sepia",
        intPreferencesKey("style_opacity") to 140,
      )
    assertEquals(WidgetTheme.System, prefs.widgetStyle().theme)
    assertEquals(100, prefs.widgetStyle().backgroundOpacity)
  }
}
