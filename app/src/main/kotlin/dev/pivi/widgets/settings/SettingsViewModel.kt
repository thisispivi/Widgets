package dev.pivi.widgets.settings

import android.content.Context
import android.graphics.BitmapFactory
import android.os.PowerManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.BuildConfig
import dev.pivi.widgets.core.common.IoDispatcher
import dev.pivi.widgets.core.common.catchingCancellable
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.model.HealthProvider
import dev.pivi.widgets.core.model.Settings
import dev.pivi.widgets.core.model.TemperatureUnit
import dev.pivi.widgets.feature.health.HealthRepository
import dev.pivi.widgets.refresh.RefreshScheduler
import dev.pivi.widgets.widgets.WidgetRefresher
import java.net.URL
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Saves the settings that live on this screen and redraws the widget after each change. */
@HiltViewModel
internal class SettingsViewModel
@Inject
constructor(
  @param:ApplicationContext private val context: Context,
  @param:IoDispatcher private val io: CoroutineDispatcher,
  private val settings: SettingsRepository,
  private val health: HealthRepository,
  private val scheduler: RefreshScheduler,
  private val refresher: WidgetRefresher,
) : ViewModel() {
  val state: StateFlow<Settings> =
    settings.settings.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
      Settings(),
    )

  private val mutableAvatar = MutableStateFlow<ImageBitmap?>(null)

  /** The author's picture for the About section; `null` until loaded, and offline. */
  val avatar: StateFlow<ImageBitmap?> = mutableAvatar.asStateFlow()

  /** This build as the About section names it, such as `v3.1.0 · abc1234 · 30 Nov 2026`. */
  val buildLine: String =
    buildLine(
      context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty(),
      BuildConfig.COMMIT,
      BuildConfig.COMMIT_DATE,
      context.resources.configuration.locales[0],
    )

  init {
    viewModelScope.launch {
      mutableAvatar.value =
        withContext(io) {
          catchingCancellable {
            URL(AUTHOR_AVATAR).openStream().use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
          }
            .getOrNull()
        }
    }
  }

  private val power = context.getSystemService(PowerManager::class.java)
  private val mutableUnrestricted = MutableStateFlow(isUnrestricted())

  /**
   * Whether battery optimization leaves the app alone. Optimized, Android rations the background
   * time of an app it sees as unused, which a widget-only app always is, and the widget can stop
   * updating until the app is opened again.
   */
  val unrestricted: StateFlow<Boolean> = mutableUnrestricted.asStateFlow()

  /** Re-reads [unrestricted] after the owner comes back from the system's dialog. */
  fun recheckBattery() {
    mutableUnrestricted.value = isUnrestricted()
  }

  private fun isUnrestricted() = power.isIgnoringBatteryOptimizations(context.packageName)

  fun setUnit(unit: TemperatureUnit) = save { settings.setTemperatureUnit(unit) }

  fun setFirstDay(day: DayOfWeek?) = save { settings.setFirstDayOfWeek(day) }

  fun setShowHolidays(show: Boolean) = save { settings.setShowHolidays(show) }

  /* Another source has other permissions: re-read access, re-time its job, and read it now. */
  fun setHealthProvider(provider: HealthProvider) = save {
    settings.setHealthProvider(provider)
    health.recheck()
    scheduler.scheduleAll()
    health.refresh()
  }

  /** Fetches everything now instead of at the next scheduled run. */
  fun refreshNow() = scheduler.refreshNow()

  private fun save(block: suspend () -> Unit) {
    viewModelScope.launch {
      block()
      refresher.refresh()
    }
  }

  private companion object {
    const val STOP_TIMEOUT_MS = 5_000L
    const val AUTHOR_AVATAR = "https://pivi-travel-map.b-cdn.net/LinkTree/Images/Profile.png"
  }
}

/**
 * The version, the short commit and the commit's date, leaving out whatever the build did not know.
 */
internal fun buildLine(version: String, commit: String, date: String, locale: Locale): String =
  listOfNotNull(
      "v$version".takeIf { version.isNotEmpty() },
      commit.ifEmpty { null },
      date
        .ifEmpty { null }
        ?.let {
          runCatching { LocalDate.parse(it) }
            .getOrNull()
            ?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
        },
    )
    .joinToString(" · ")
