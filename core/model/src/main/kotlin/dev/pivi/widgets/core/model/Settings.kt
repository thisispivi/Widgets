package dev.pivi.widgets.core.model

import java.time.DayOfWeek

/** How temperatures are shown. Forecasts are stored in Celsius and converted only for display. */
public enum class TemperatureUnit {
  Celsius,
  Fahrenheit;

  /** [celsius] in this unit. */
  @Suppress("MagicNumber") /* The conversion formula, not tunable values. */
  public fun fromCelsius(celsius: Double): Double =
    when (this) {
      Celsius -> celsius
      Fahrenheit -> celsius * 9 / 5 + 32
    }
}

/**
 * Where today's activity totals come from. [Auto] uses Samsung Health when it is on the phone and
 * Health Connect otherwise, so a phone without Samsung Health still gets the section.
 */
public enum class HealthProvider {
  Auto,
  SamsungHealth,
  HealthConnect,
}

/** A place picked for the forecast, by search or from the phone's location. */
public data class WeatherLocation(
  val name: String,
  val latitude: Double,
  val longitude: Double,
)

/** The light the widget toggles: a Hue light or a whole Hue room, as picked in settings. */
public data class LightDevice(val id: String, val name: String)

/**
 * The paired Philips Hue Bridge.
 *
 * @property address its address on the home network, as discovery found it.
 * @property key the application key the bridge issued when its link button was pressed. It lets any
 *   device on the home network switch the lights, so it stays in the app's private storage.
 * @property id the bridge id discovery announced; its certificate's common name must match it.
 * @property pin the SHA-256 of the certificate key the bridge showed at pairing, Base64. Every
 *   later connection must show the same key, so a device that takes over the address cannot read
 *   the key.
 */
public data class HueBridge(val address: String, val key: String, val id: String, val pin: String)

/**
 * Every user setting.
 *
 * @property calendarIds the calendars that count for the month grid; `null` means every visible
 *   calendar, so a calendar added later is included without a visit to settings.
 * @property firstDayOfWeek `null` follows the locale.
 * @property followLocation the weather place follows the phone: each refresh replaces [location]
 *   with where the phone is.
 * @property showHolidays the month grid includes one public-holidays calendar. Off by default:
 *   every Google account subscribes to its own copy, so they would otherwise fill the grid.
 */
public data class Settings(
  val location: WeatherLocation? = null,
  val followLocation: Boolean = false,
  val calendarIds: Set<Long>? = null,
  val showHolidays: Boolean = false,
  val light: LightDevice? = null,
  val hueBridge: HueBridge? = null,
  val temperatureUnit: TemperatureUnit = TemperatureUnit.Celsius,
  val firstDayOfWeek: DayOfWeek? = null,
  val healthProvider: HealthProvider = HealthProvider.Auto,
)
