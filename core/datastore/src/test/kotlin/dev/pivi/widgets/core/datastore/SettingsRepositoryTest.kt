package dev.pivi.widgets.core.datastore

import dev.pivi.widgets.core.model.HueBridge
import dev.pivi.widgets.core.model.LightDevice
import dev.pivi.widgets.core.model.Settings
import dev.pivi.widgets.core.model.TemperatureUnit
import dev.pivi.widgets.core.model.WeatherLocation
import dev.pivi.widgets.core.testing.FakePreferencesDataStore
import java.time.DayOfWeek
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsRepositoryTest {
  @Test
  fun `a fresh install has the defaults`() = runTest {
    assertEquals(Settings(), repository().settings.first())
  }

  @Test
  fun `every setting round-trips and clears`() = runTest {
    val repository = repository()
    val place = WeatherLocation("Cagliari", 39.22, 9.11)
    repository.setLocation(place)
    repository.setFollowLocation(true)
    repository.setCalendarIds(setOf(1L, 4L))
    repository.setShowHolidays(true)
    repository.setLight(LightDevice("hue-1", "Lamp"))
    repository.setHueBridge(HueBridge("192.168.1.57", "key"))
    repository.setTemperatureUnit(TemperatureUnit.Fahrenheit)
    repository.setFirstDayOfWeek(DayOfWeek.SUNDAY)
    assertEquals(
      Settings(
        place,
        true,
        setOf(1L, 4L),
        true,
        LightDevice("hue-1", "Lamp"),
        HueBridge("192.168.1.57", "key"),
        TemperatureUnit.Fahrenheit,
        DayOfWeek.SUNDAY,
      ),
      repository.settings.first(),
    )

    repository.setLocation(null)
    repository.setCalendarIds(null)
    repository.setLight(null)
    repository.setHueBridge(null)
    repository.setFirstDayOfWeek(null)
    repository.setFollowLocation(false)
    repository.setShowHolidays(false)
    assertEquals(
      Settings(temperatureUnit = TemperatureUnit.Fahrenheit),
      repository.settings.first(),
    )
  }

  private fun repository() = SettingsRepository(FakePreferencesDataStore())
}
