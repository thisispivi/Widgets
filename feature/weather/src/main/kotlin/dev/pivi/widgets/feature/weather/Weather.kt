package dev.pivi.widgets.feature.weather

import dev.pivi.widgets.core.model.TemperatureUnit
import java.time.Duration
import java.time.Instant
import kotlinx.serialization.Serializable

/** Conditions the widget distinguishes, from mildest to most severe. */
public enum class WeatherCondition {
  Clear,
  PartlyCloudy,
  Cloudy,
  Fog,
  Drizzle,
  Rain,
  Snow,
  Thunderstorm;

  internal companion object {
    /** The WMO weather interpretation code Open-Meteo reports, grouped. */
    @Suppress("MagicNumber", "CyclomaticComplexMethod") /* The WMO code table. */
    fun fromWmo(code: Int): WeatherCondition =
      when (code) {
        0,
        1 -> Clear
        2 -> PartlyCloudy
        3 -> Cloudy
        45,
        48 -> Fog
        in 51..57 -> Drizzle
        in 61..67,
        in 80..82 -> Rain
        in 71..77,
        85,
        86 -> Snow
        in 95..99 -> Thunderstorm
        else -> Cloudy
      }
  }
}

/**
 * The current conditions the header draws.
 *
 * @property stale the snapshot is older than three hours, so the widget shows its age.
 * @property ageHours whole hours since the snapshot was fetched.
 * @property followsPhone the place is where the phone is, not one picked by name.
 */
public data class WeatherReport(
  val place: String,
  val unit: TemperatureUnit,
  val condition: WeatherCondition,
  val isDay: Boolean,
  val temperature: Double,
  val high: Double?,
  val low: Double?,
  val updatedAt: Instant,
  val stale: Boolean,
  val ageHours: Int,
  val followsPhone: Boolean = false,
)

/** The persisted forecast for one place. */
@Serializable
internal data class WeatherSnapshot(
  val latitude: Double,
  val longitude: Double,
  val zone: String,
  val fetchedAt: Long,
  val temperature: Double,
  val weatherCode: Int,
  val isDay: Boolean,
  val high: Double?,
  val low: Double?,
) {
  /** Whether this snapshot was fetched for the place now in settings. */
  fun isFor(latitude: Double, longitude: Double): Boolean =
    this.latitude == latitude && this.longitude == longitude
}

private val StaleAfter = Duration.ofHours(3)

/** Parses at the edge. */
internal fun ForecastResponse.toSnapshot(
  latitude: Double,
  longitude: Double,
  fetchedAt: Instant,
): WeatherSnapshot =
  WeatherSnapshot(
    latitude = latitude,
    longitude = longitude,
    zone = timezone,
    fetchedAt = fetchedAt.epochSecond,
    temperature = current.temperature,
    weatherCode = current.weatherCode,
    isDay = current.isDay == 1,
    high = daily.max.firstOrNull(),
    low = daily.min.firstOrNull(),
  )

/** The snapshot as of [now]: only its age depends on the time. */
internal fun WeatherSnapshot.toReport(
  place: String,
  unit: TemperatureUnit,
  now: Instant,
): WeatherReport {
  val updatedAt = Instant.ofEpochSecond(fetchedAt)
  return WeatherReport(
    place = place,
    unit = unit,
    condition = WeatherCondition.fromWmo(weatherCode),
    isDay = isDay,
    temperature = temperature,
    high = high,
    low = low,
    updatedAt = updatedAt,
    stale = Duration.between(updatedAt, now) > StaleAfter,
    ageHours = Duration.between(updatedAt, now).toHours().toInt(),
  )
}
