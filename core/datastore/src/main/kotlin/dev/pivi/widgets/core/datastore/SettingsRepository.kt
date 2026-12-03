package dev.pivi.widgets.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dev.pivi.widgets.core.model.HealthProvider
import dev.pivi.widgets.core.model.HueBridge
import dev.pivi.widgets.core.model.LightDevice
import dev.pivi.widgets.core.model.Settings
import dev.pivi.widgets.core.model.TemperatureUnit
import dev.pivi.widgets.core.model.WeatherLocation
import java.time.DayOfWeek
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Every user setting, persisted in one Preferences DataStore. */
public class SettingsRepository(private val store: DataStore<Preferences>) {
  /** The current settings; emits again whenever one changes. */
  public val settings: Flow<Settings> = store.data.map { it.toSettings() }

  /** Sets the forecast place, or clears it with `null`. */
  public suspend fun setLocation(location: WeatherLocation?) {
    store.edit {
      it.putOrRemove(LocationName, location?.name)
      it.putOrRemove(LocationLatitude, location?.latitude)
      it.putOrRemove(LocationLongitude, location?.longitude)
    }
  }

  /** Whether the forecast place follows the phone's position. */
  public suspend fun setFollowLocation(follow: Boolean) {
    store.edit { it[FollowLocation] = follow }
  }

  /** Sets the calendars that count; `null` goes back to every visible calendar. */
  public suspend fun setCalendarIds(ids: Set<Long>?) {
    store.edit { it.putOrRemove(CalendarIds, ids?.mapTo(mutableSetOf()) { id -> id.toString() }) }
  }

  /** Whether the month grid shows public holidays. */
  public suspend fun setShowHolidays(show: Boolean) {
    store.edit { it[ShowHolidays] = show }
  }

  /** Sets the light the widget toggles, or clears it. */
  public suspend fun setLight(device: LightDevice?) {
    store.edit {
      it.putOrRemove(LightId, device?.id)
      it.putOrRemove(LightName, device?.name)
    }
  }

  /** Saves the paired Hue Bridge, or forgets it with `null`. */
  public suspend fun setHueBridge(bridge: HueBridge?) {
    store.edit {
      it.putOrRemove(HueAddress, bridge?.address)
      it.putOrRemove(HueKey, bridge?.key)
      it.putOrRemove(HueId, bridge?.id)
      it.putOrRemove(HuePin, bridge?.pin)
    }
  }

  /** Sets the unit temperatures are shown in. */
  public suspend fun setTemperatureUnit(unit: TemperatureUnit) {
    store.edit { it[Unit] = unit.name }
  }

  /** Sets the first day of the week; `null` follows the locale. */
  public suspend fun setFirstDayOfWeek(day: DayOfWeek?) {
    store.edit { it.putOrRemove(FirstDayOfWeek, day?.name) }
  }

  /** Sets where the health totals come from. */
  public suspend fun setHealthProvider(provider: HealthProvider) {
    store.edit { it[Health] = provider.name }
  }

  private companion object {
    val LocationName = stringPreferencesKey("location_name")
    val LocationLatitude = doublePreferencesKey("location_latitude")
    val LocationLongitude = doublePreferencesKey("location_longitude")
    val FollowLocation = booleanPreferencesKey("follow_location")
    val CalendarIds = stringSetPreferencesKey("calendar_ids")
    val ShowHolidays = booleanPreferencesKey("show_holidays")
    val LightId = stringPreferencesKey("light_id")
    val LightName = stringPreferencesKey("light_name")
    val HueAddress = stringPreferencesKey("hue_address")
    val HueKey = stringPreferencesKey("hue_key")
    val HueId = stringPreferencesKey("hue_id")
    val HuePin = stringPreferencesKey("hue_pin")
    val Unit = stringPreferencesKey("temperature_unit")
    val FirstDayOfWeek = stringPreferencesKey("first_day_of_week")
    val Health = stringPreferencesKey("health_provider")

    fun Preferences.toSettings(): Settings {
      val name = this[LocationName]
      val latitude = this[LocationLatitude]
      val longitude = this[LocationLongitude]
      val lightId = this[LightId]
      return Settings(
        location =
          if (name != null && latitude != null && longitude != null) {
            WeatherLocation(name, latitude, longitude)
          } else {
            null
          },
        followLocation = this[FollowLocation] ?: false,
        calendarIds = this[CalendarIds]?.mapNotNullTo(mutableSetOf()) { it.toLongOrNull() },
        showHolidays = this[ShowHolidays] ?: false,
        light = lightId?.let { LightDevice(it, this[LightName].orEmpty()) },
        hueBridge = hueBridge(),
        /* A value from a newer build that this one does not know falls back to the default. */
        temperatureUnit =
          TemperatureUnit.entries.firstOrNull { it.name == this[Unit] } ?: TemperatureUnit.Celsius,
        firstDayOfWeek = DayOfWeek.entries.firstOrNull { it.name == this[FirstDayOfWeek] },
        healthProvider =
          HealthProvider.entries.firstOrNull { it.name == this[Health] } ?: HealthProvider.Auto,
      )
    }

    /*
     * A pairing from before the bridge's certificate was pinned has no id or pin: it reads as not
     * paired, so the owner pairs once more over TLS instead of the old key going out in cleartext.
     */
    fun Preferences.hueBridge(): HueBridge? {
      val address = this[HueAddress] ?: return null
      val key = this[HueKey] ?: return null
      val id = this[HueId] ?: return null
      val pin = this[HuePin] ?: return null
      return HueBridge(address, key, id, pin)
    }

    fun <T> MutablePreferences.putOrRemove(key: Preferences.Key<T>, value: T?) {
      if (value == null) remove(key) else set(key, value)
    }
  }
}
