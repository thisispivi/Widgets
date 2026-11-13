package dev.pivi.widgets.feature.weather

import dev.pivi.widgets.core.model.WeatherLocation
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.serialization.kotlinx.json.json
import java.util.Locale
import javax.inject.Inject
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Open-Meteo's forecast and geocoding endpoints. Neither needs a key. */
internal class OpenMeteoClient @Inject constructor(private val http: HttpClient) {
  /**
   * Current conditions, 48 hourly slots and two days of highs and lows. Times come as Unix seconds,
   * so a DST change inside the window cannot shift them, and `timezone=auto` returns the place's
   * zone for the morning and afternoon windows.
   */
  suspend fun forecast(latitude: Double, longitude: Double): ForecastResponse =
    http
      .get("https://api.open-meteo.com/v1/forecast") {
        parameter("latitude", latitude)
        parameter("longitude", longitude)
        parameter("current", "temperature_2m,weather_code,is_day")
        parameter("hourly", "temperature_2m,weather_code")
        parameter("daily", "temperature_2m_max,temperature_2m_min")
        parameter("timezone", "auto")
        parameter("forecast_days", 2)
        parameter("timeformat", "unixtime")
      }
      .body()

  /** Places matching [name], best match first. */
  suspend fun search(name: String): List<Place> =
    http
      .get("https://geocoding-api.open-meteo.com/v1/search") {
        parameter("name", name)
        parameter("count", SEARCH_RESULTS)
        parameter("language", Locale.getDefault().language)
        parameter("format", "json")
      }
      .body<GeocodingResponse>()
      .results
      .orEmpty()
}

private const val SEARCH_RESULTS = 10
private const val TIMEOUT_MS = 15_000L

/** Client settings shared by the app's client and the tests' mock client. */
internal fun HttpClientConfig<*>.openMeteoDefaults() {
  expectSuccess = true
  install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
  install(HttpTimeout) { requestTimeoutMillis = TIMEOUT_MS }
}

/** The forecast response, limited to the fields requested. */
@Serializable
internal data class ForecastResponse(
  val timezone: String,
  val current: Current,
  val hourly: Hourly,
  val daily: Daily,
) {
  /** Conditions now. */
  @Serializable
  data class Current(
    @SerialName("temperature_2m") val temperature: Double,
    @SerialName("weather_code") val weatherCode: Int,
    @SerialName("is_day") val isDay: Int,
  )

  /** Parallel arrays, one entry per hour; a value Open-Meteo lacks comes as `null`. */
  @Serializable
  data class Hourly(
    val time: List<Long>,
    @SerialName("temperature_2m") val temperature: List<Double?>,
    @SerialName("weather_code") val weatherCode: List<Int?>,
  )

  /** Parallel arrays, one entry per day, today first. */
  @Serializable
  data class Daily(
    @SerialName("temperature_2m_max") val max: List<Double?>,
    @SerialName("temperature_2m_min") val min: List<Double?>,
  )
}

/** A geocoding response; `results` is absent, not empty, when nothing matches. */
@Serializable internal data class GeocodingResponse(val results: List<Place>? = null)

/** One geocoding match. */
@Serializable
internal data class Place(
  val name: String,
  val latitude: Double,
  val longitude: Double,
  val country: String? = null,
  val admin1: String? = null,
) {
  /** "Cagliari, Sardinia, Italy", to tell same-named places apart in the search list. */
  val label: String
    get() = listOfNotNull(name, admin1, country).distinct().joinToString(", ")

  /** The place as the setting stores it: the short name is enough on the widget. */
  fun toLocation(): WeatherLocation = WeatherLocation(name, latitude, longitude)
}
