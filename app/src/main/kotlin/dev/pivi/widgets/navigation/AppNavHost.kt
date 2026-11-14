package dev.pivi.widgets.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navDeepLink
import androidx.navigation.toRoute
import dev.pivi.widgets.R
import dev.pivi.widgets.accounts.AccountsRoute as AccountsScreenRoute
import dev.pivi.widgets.core.designsystem.BAR_ALPHA
import dev.pivi.widgets.core.designsystem.PiviTopBar
import dev.pivi.widgets.core.designsystem.R as DesignR
import dev.pivi.widgets.core.model.DeepLinks
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.feature.calendar.CalendarPickerRoute
import dev.pivi.widgets.feature.mail.MailReaderRoute
import dev.pivi.widgets.feature.smarthome.LightPickerRoute as LightPickerScreen
import dev.pivi.widgets.feature.weather.WeatherLocationRoute
import dev.pivi.widgets.gallery.GalleryRoute as GalleryScreenRoute
import dev.pivi.widgets.settings.SettingsRoute as SettingsScreenRoute
import kotlin.reflect.KClass
import kotlinx.serialization.Serializable

/** The widget gallery, where the app opens. */
@Serializable internal data object GalleryRoute

/** The accounts, optionally highlighting one section's row (a [Section] name). */
@Serializable internal data class AccountsRoute(val section: String? = null)

/** Settings. */
@Serializable internal data object SettingsRoute

/** The weather location setting. */
@Serializable internal data object WeatherLocationRoute

/** The calendars setting. */
@Serializable internal data object CalendarPickerRoute

/** The light setting. */
@Serializable internal data object LightPickerRoute

/** The mail reader on the message with Gmail id [id]; the mail widget's deep link. */
@Serializable internal data class MailRoute(val id: String = "")

/* The three tabs: the route to open, the class the back stack is matched by, title and icon. */
private enum class Tab(val route: Any, val type: KClass<*>, val title: Int, val icon: Int) {
  Widgets(GalleryRoute, GalleryRoute::class, R.string.tab_widgets, DesignR.drawable.ic_widgets),
  Accounts(
    AccountsRoute(),
    AccountsRoute::class,
    R.string.tab_accounts,
    DesignR.drawable.ic_account_circle,
  ),
  Settings(
    SettingsRoute,
    SettingsRoute::class,
    R.string.settings_title,
    DesignR.drawable.ic_settings,
  ),
}

/**
 * Every screen. The three tabs share a top bar and a navigation bar; the pickers open on top of
 * them with their own. Widget deep links use the [DeepLinks] URIs, which these routes match, so a
 * widget tap opens the right screen directly.
 */
@Composable
internal fun AppNavHost(navController: NavHostController) {
  val back: () -> Unit = { navController.popBackStack() }
  val entry by navController.currentBackStackEntryAsState()
  val tab = Tab.entries.firstOrNull { entry?.destination?.hasRoute(it.type) == true }
  Scaffold(
    containerColor = Color.Transparent,
    topBar = { if (tab != null) PiviTopBar(stringResource(tab.title)) },
    bottomBar = {
      if (tab != null) {
        NavigationBar(
          containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = BAR_ALPHA)
        ) {
          Tab.entries.forEach { item ->
            NavigationBarItem(
              selected = item == tab,
              onClick = {
                navController.navigate(item.route) {
                  popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                  launchSingleTop = true
                  restoreState = true
                }
              },
              icon = { Icon(painterResource(item.icon), contentDescription = null) },
              label = { Text(stringResource(item.title)) },
            )
          }
        }
      }
    },
  ) { padding ->
    val content = padding.withGutter()
    NavHost(navController = navController, startDestination = GalleryRoute) {
      composable<GalleryRoute> { GalleryScreenRoute(contentPadding = content) }
      composable<AccountsRoute>(
        deepLinks = listOf(navDeepLink<AccountsRoute>(basePath = DeepLinks.ACCOUNTS))
      ) { entry ->
        val section = entry.toRoute<AccountsRoute>().section
        AccountsScreenRoute(
          highlighted = Section.entries.firstOrNull { it.name == section },
          contentPadding = content,
          onOpenWeatherLocation = { navController.navigate(WeatherLocationRoute) },
          onOpenLightPicker = { navController.navigate(LightPickerRoute) },
        )
      }
      composable<SettingsRoute> {
        SettingsScreenRoute(
          contentPadding = content,
          onOpenWeatherLocation = { navController.navigate(WeatherLocationRoute) },
          onOpenCalendars = { navController.navigate(CalendarPickerRoute) },
          onOpenLight = { navController.navigate(LightPickerRoute) },
        )
      }
      composable<WeatherLocationRoute> { WeatherLocationRoute(onBack = back) }
      composable<CalendarPickerRoute> { CalendarPickerRoute(onBack = back) }
      composable<LightPickerRoute> { LightPickerScreen(onBack = back) }
      composable<MailRoute>(deepLinks = listOf(navDeepLink<MailRoute>(basePath = DeepLinks.MAIL))) {
        MailReaderRoute(onBack = back)
      }
    }
  }
}

/* The scaffold's insets plus the 16dp gutter the tab screens scroll inside. */
@Composable
private fun PaddingValues.withGutter(): PaddingValues {
  val direction = LocalLayoutDirection.current
  return PaddingValues(
    start = calculateStartPadding(direction) + GUTTER,
    top = calculateTopPadding() + GUTTER / 2,
    end = calculateEndPadding(direction) + GUTTER,
    bottom = calculateBottomPadding() + GUTTER,
  )
}

private val GUTTER = 16.dp
