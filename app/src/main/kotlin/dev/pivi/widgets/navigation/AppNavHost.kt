package dev.pivi.widgets.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navDeepLink
import androidx.navigation.toRoute
import dev.pivi.widgets.core.model.DeepLinks
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.feature.alarms.AlarmEditorRoute as AlarmEditorScreen
import dev.pivi.widgets.feature.alarms.AlarmListRoute
import dev.pivi.widgets.feature.calendar.CalendarPickerRoute
import dev.pivi.widgets.feature.smarthome.LightPickerRoute as LightPickerScreen
import dev.pivi.widgets.feature.weather.WeatherLocationRoute
import dev.pivi.widgets.onboarding.OnboardingRoute as OnboardingScreenRoute
import dev.pivi.widgets.settings.SettingsRoute as SettingsScreenRoute
import kotlinx.serialization.Serializable

/** Onboarding, optionally highlighting one section's row (a [Section] name). */
@Serializable internal data class OnboardingRoute(val section: String? = null)

/** Settings. */
@Serializable internal data object SettingsRoute

/** The weather location setting. */
@Serializable internal data object WeatherLocationRoute

/** The calendars setting. */
@Serializable internal data object CalendarPickerRoute

/** The light setting. */
@Serializable internal data object LightPickerRoute

/** The alarm list. */
@Serializable internal data object AlarmsRoute

/** One alarm's editor; 0 creates a new alarm. */
@Serializable internal data class AlarmEditorRoute(val id: Long = 0)

/**
 * Every screen. Widget deep links use the [DeepLinks] URIs, which these routes match, so a widget
 * tap opens the right screen directly.
 */
@Composable
internal fun AppNavHost(navController: NavHostController) {
  val back: () -> Unit = { navController.popBackStack() }
  NavHost(navController = navController, startDestination = OnboardingRoute()) {
    composable<OnboardingRoute>(
      deepLinks = listOf(navDeepLink<OnboardingRoute>(basePath = DeepLinks.ONBOARDING))
    ) { entry ->
      val section = entry.toRoute<OnboardingRoute>().section
      OnboardingScreenRoute(
        highlighted = Section.entries.firstOrNull { it.name == section },
        onOpenSettings = { navController.navigate(SettingsRoute) },
        onOpenWeatherLocation = { navController.navigate(WeatherLocationRoute) },
        onOpenAlarms = { navController.navigate(AlarmsRoute) },
        onOpenLightPicker = { navController.navigate(LightPickerRoute) },
      )
    }
    composable<SettingsRoute> {
      SettingsScreenRoute(
        onBack = back,
        onOpenWeatherLocation = { navController.navigate(WeatherLocationRoute) },
        onOpenCalendars = { navController.navigate(CalendarPickerRoute) },
        onOpenLight = { navController.navigate(LightPickerRoute) },
      )
    }
    composable<WeatherLocationRoute> { WeatherLocationRoute(onBack = back) }
    composable<CalendarPickerRoute> { CalendarPickerRoute(onBack = back) }
    composable<LightPickerRoute> { LightPickerScreen(onBack = back) }
    composable<AlarmsRoute>(deepLinks = listOf(navDeepLink { uriPattern = DeepLinks.ALARMS })) {
      AlarmListRoute(onEdit = { navController.navigate(AlarmEditorRoute(it)) }, onBack = back)
    }
    composable<AlarmEditorRoute>(
      deepLinks = listOf(navDeepLink<AlarmEditorRoute>(basePath = DeepLinks.ALARM_EDITOR))
    ) { entry ->
      AlarmEditorScreen(id = entry.toRoute<AlarmEditorRoute>().id, onBack = back)
    }
  }
}
