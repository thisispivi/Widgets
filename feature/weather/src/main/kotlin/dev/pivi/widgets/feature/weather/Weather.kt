package dev.pivi.widgets.feature.weather

import dev.pivi.widgets.core.model.TemperatureUnit
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.serialization.Serializable

/** Conditions the widget distinguishes, ordered from mildest to most severe for tie-breaks. */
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
 * Everything the weather sections draw, already windowed to "now".
 *
 * @property hours the next eight hourly slots, starting with the current hour.
 * @property morning tomorrow 06–12; `null` if the forecast does not reach it.
 * @property afternoon tomorrow 12–18.
 * @property stale the snapshot is older than three hours, so the widget shows its age.
 * @property ageHours whole hours since the snapshot was fetched.
 */
public data class WeatherReport(
  val place: String,
  val unit: TemperatureUnit,
  val condition: WeatherCondition,
  val isDay: Boolean,
  val temperature: Double,
  val high: Double?,
  val low: Double?,
  val hours: List<HourSlot>,
  val morning: DayPart?,
  val afternoon: DayPart?,
  val updatedAt: Instant,
  val stale: Boolean,
  val ageHours: Int,
)

/** One hour of the strip. */
public data class HourSlot(
  val time: LocalTime,
  val temperature: Double,
  val condition: WeatherCondition,
)

/** A block of hours summarised by its most frequent condition and its temperature range. */
public data class DayPart(val condition: WeatherCondition, val min: Double, val max: Double)

/**
 * The persisted forecast: the raw hours, not the windowed report, so the strip keeps moving between
 * fetches.
 */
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
  val hours: List<Hour>,
) {
  /** One forecast hour, starting at [time] (Unix seconds). */
  @Serializable data class Hour(val time: Long, val temperature: Double, val weatherCode: Int)

  /** Whether this snapshot was fetched for the place now in settings. */
  fun isFor(latitude: Double, longitude: Double): Boolean =
    this.latitude == latitude && this.longitude == longitude
}

/** Hourly slots at full width; the 4x5 layout shows [HOURLY_SLOTS_NARROW]. */
public const val HOURLY_SLOTS: Int = 8

/** Hourly slots on the narrow layout. */
public const val HOURLY_SLOTS_NARROW: Int = 5

private val MorningHours = 6 until 12
private val AfternoonHours = 12 until 18
private val StaleAfter = Duration.ofHours(3)

/** Parses at the edge: drops hours Open-Meteo sent without a value. */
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
    hours =
      hourly.time.indices.mapNotNull { i ->
        val temperature = hourly.temperature.getOrNull(i)
        val code = hourly.weatherCode.getOrNull(i)
        if (temperature == null || code == null) null
        else WeatherSnapshot.Hour(hourly.time[i], temperature, code)
      },
  )

/** Windows the snapshot to [now], in the forecast place's own time zone. */
internal fun WeatherSnapshot.toReport(
  place: String,
  unit: TemperatureUnit,
  now: Instant,
): WeatherReport {
  val zoneId = ZoneId.of(zone)
  val currentHour = now.atZone(zoneId).truncatedTo(ChronoUnit.HOURS).toEpochSecond()
  val tomorrow = now.atZone(zoneId).toLocalDate().plusDays(1)
  val updatedAt = Instant.ofEpochSecond(fetchedAt)
  return WeatherReport(
    place = place,
    unit = unit,
    condition = WeatherCondition.fromWmo(weatherCode),
    isDay = isDay,
    temperature = temperature,
    high = high,
    low = low,
    hours =
      hours
        .filter { it.time >= currentHour }
        .take(HOURLY_SLOTS)
        .map {
          HourSlot(
            Instant.ofEpochSecond(it.time).atZone(zoneId).toLocalTime(),
            it.temperature,
            WeatherCondition.fromWmo(it.weatherCode),
          )
        },
    morning = dayPart(tomorrow, MorningHours, zoneId),
    afternoon = dayPart(tomorrow, AfternoonHours, zoneId),
    updatedAt = updatedAt,
    stale = Duration.between(updatedAt, now) > StaleAfter,
    ageHours = Duration.between(updatedAt, now).toHours().toInt(),
  )
}

private fun WeatherSnapshot.dayPart(date: LocalDate, hoursOfDay: IntRange, zone: ZoneId): DayPart? {
  val inPart = hours.filter {
    val local = Instant.ofEpochSecond(it.time).atZone(zone)
    local.toLocalDate() == date && local.hour in hoursOfDay
  }
  if (inPart.isEmpty()) return null
  return DayPart(
    condition = dominant(inPart.map { WeatherCondition.fromWmo(it.weatherCode) }),
    min = inPart.minOf { it.temperature },
    max = inPart.maxOf { it.temperature },
  )
}

/** The most frequent condition; a tie goes to the more severe one, which is the one to plan for. */
internal fun dominant(conditions: List<WeatherCondition>): WeatherCondition =
  conditions
    .groupingBy { it }
    .eachCount()
    .entries
    .maxWith(compareBy({ it.value }, { it.key.ordinal }))
    .key
