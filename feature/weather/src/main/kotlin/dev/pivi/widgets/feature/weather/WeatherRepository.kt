package dev.pivi.widgets.feature.weather

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.core.common.catchingCancellable
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.datastore.SnapshotStore
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.core.model.WeatherLocation
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/**
 * The forecast for the place in settings. The last good forecast is persisted, so the widget keeps
 * it through a failed refresh or no network, and only a place with no forecast at all shows an
 * error.
 */
@Singleton
public class WeatherRepository
internal constructor(
  private val context: Context,
  private val settings: SettingsRepository,
  private val snapshots: SnapshotStore,
  private val client: OpenMeteoClient,
  private val clock: Clock,
  private val locate: suspend (known: WeatherLocation?) -> WeatherLocation?,
) {
  /* Hilt injects the phone's position; tests call the primary constructor with a fake. */
  @Inject
  internal constructor(
    @ApplicationContext context: Context,
    settings: SettingsRepository,
    snapshots: SnapshotStore,
    client: OpenMeteoClient,
    clock: Clock,
  ) : this(context, settings, snapshots, client, clock, { currentLocation(context, it) })

  /* In memory on purpose: after a restart the next refresh decides again. */
  private val lastError = MutableStateFlow<String?>(null)

  /** What the weather sections render. */
  public val state: Flow<SectionState<WeatherReport>> =
    combine(settings.settings, snapshots.flow(KEY, WeatherSnapshot.serializer()), lastError) {
      settings,
      snapshot,
      error ->
      val location = settings.location
      when {
        location == null -> SectionState.NeedsSetup(Section.Weather)
        snapshot != null && snapshot.isFor(location.latitude, location.longitude) ->
          SectionState.Ready(
            snapshot
              .toReport(location.name, settings.temperatureUnit, clock.instant())
              .copy(followsPhone = settings.followLocation)
          )
        error != null -> SectionState.Error(error)
        else -> SectionState.Loading
      }
    }

  /**
   * Fetches and persists the forecast for the current place; does nothing without one. When the
   * place follows the phone, the place moves with it once the forecast there has arrived, so a
   * failed fetch keeps the last place and its forecast.
   */
  public suspend fun refresh(): Result<Unit> {
    val before = settings.settings.first()
    /* A failed fix keeps the last place: the forecast is still close enough. */
    val here =
      if (before.followLocation) catchingCancellable { locate(before.location) }.getOrNull()
      else null
    val location = here ?: before.location ?: return Result.success(Unit)
    return catchingCancellable {
      val response = client.forecast(location.latitude, location.longitude)
      snapshots.save(
        KEY,
        WeatherSnapshot.serializer(),
        response.toSnapshot(location.latitude, location.longitude, clock.instant()),
      )
      /* The owner may have chosen a fixed place while the forecast loaded; that choice wins. */
      if (location != before.location && settings.settings.first().followLocation) {
        settings.setLocation(location)
      }
    }
      .onSuccess { lastError.value = null }
      .onFailure { lastError.value = context.getString(R.string.weather_error) }
  }

  /** Places matching [query], labelled to tell same-named places apart. */
  public suspend fun search(query: String): Result<List<Pair<String, WeatherLocation>>> =
    catchingCancellable {
      client.search(query).map { it.label to it.toLocation() }
    }

  /** Saves [location] as a fixed forecast place and fetches its forecast. */
  public suspend fun choose(location: WeatherLocation): Result<Unit> {
    settings.setFollowLocation(false)
    settings.setLocation(location)
    return refresh()
  }

  /** Makes the forecast place follow the phone, starting from [here]. */
  public suspend fun follow(here: WeatherLocation): Result<Unit> {
    settings.setLocation(here)
    settings.setFollowLocation(true)
    return refresh()
  }

  private companion object {
    const val KEY = "weather"
  }
}
