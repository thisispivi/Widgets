package dev.pivi.widgets.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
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
import dev.pivi.widgets.core.designsystem.LocalGlassColors
import dev.pivi.widgets.core.designsystem.R as DesignR
import dev.pivi.widgets.core.model.DeepLinks
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.feature.calendar.CalendarPickerRoute
import dev.pivi.widgets.feature.smarthome.LightPickerRoute as LightPickerScreen
import dev.pivi.widgets.feature.weather.WeatherLocationRoute
import dev.pivi.widgets.gallery.GalleryRoute as GalleryScreenRoute
import dev.pivi.widgets.settings.SettingsRoute as SettingsScreenRoute
import kotlin.math.sign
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
 * Every screen. The three tabs scroll under their own large headers with a floating navigation bar
 * on top; the pickers open over them with a top bar of their own. Widget deep links use the
 * [DeepLinks] URIs, which these routes match, so a widget tap opens the right screen directly.
 */
@Composable
internal fun AppNavHost(navController: NavHostController) {
  val back: () -> Unit = { navController.popBackStack() }
  val entry by navController.currentBackStackEntryAsState()
  val tab = Tab.entries.firstOrNull { entry?.destination?.hasRoute(it.type) == true }
  /* The bar keeps showing the last tab while it slides away under a picker. */
  var lastTab by remember { mutableStateOf(Tab.Widgets) }
  LaunchedEffect(tab) { if (tab != null) lastTab = tab }
  val content = tabPadding()
  Box(Modifier.fillMaxSize()) {
    NavHost(
      navController = navController,
      startDestination = GalleryRoute,
      enterTransition = { enter() },
      exitTransition = { exit() },
      popEnterTransition = { enter() },
      popExitTransition = { exit() },
    ) {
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
    }
    if (tab != null) StatusBarScrim(Modifier.align(Alignment.TopCenter))
    AnimatedVisibility(
      visible = tab != null,
      enter = slideInVertically(tween(MOTION_MS)) { it } + fadeIn(tween(MOTION_MS)),
      exit = slideOutVertically(tween(MOTION_MS)) { it } + fadeOut(tween(MOTION_MS)),
      modifier = Modifier.align(Alignment.BottomCenter),
    ) {
      TabBar(
        selected = tab ?: lastTab,
        onSelect = { item ->
          navController.navigate(item.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
          }
        },
      )
    }
  }
}

/*
 * Screens slide a little and fade, in the direction of travel: towards a tab to the right or into
 * a picker comes from the right, back to a tab on the left or out of a picker from the left. A
 * short slide, not a full page, so the floating glass does not sweep across the screen.
 */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.direction(): Int {
  val from = initialState.destination.tabIndex()
  val to = targetState.destination.tabIndex()
  return when {
    from >= 0 && to >= 0 -> (to - from).sign
    to < 0 -> 1
    else -> -1
  }
}

private fun NavDestination.tabIndex(): Int = Tab.entries.indexOfFirst { hasRoute(it.type) }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.enter(): EnterTransition {
  val direction = direction()
  return fadeIn(tween(MOTION_MS)) +
    slideInHorizontally(tween(MOTION_MS)) { it / SLIDE_FRACTION * direction }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.exit(): ExitTransition {
  val direction = direction()
  return fadeOut(tween(MOTION_MS)) +
    slideOutHorizontally(tween(MOTION_MS)) { -it / SLIDE_FRACTION * direction }
}

/*
 * A pill of glass floating above the content, as One UI and Material 3 Expressive draw their
 * bottom bars: the selected tab is a filled capsule with its label, the others only their icon,
 * so the bar stays small and each target stays at least 48dp.
 */
@Composable
private fun TabBar(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
  val glass = LocalGlassColors.current
  Surface(
    modifier = modifier.navigationBarsPadding().padding(bottom = 12.dp),
    shape = RoundedCornerShape(BAR_CORNER),
    /* No shadow: through a see-through surface it draws as a lighter block behind the tabs. */
    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = TAB_BAR_ALPHA),
    border = BorderStroke(1.dp, Brush.linearGradient(glass.rim)),
  ) {
    Row(
      modifier = Modifier.padding(6.dp).selectableGroup(),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Tab.entries.forEach { item -> TabItem(item, item == selected) { onSelect(item) } }
    }
  }
}

@Composable
private fun TabItem(tab: Tab, selected: Boolean, onClick: () -> Unit) {
  val scheme = MaterialTheme.colorScheme
  val container by
    animateColorAsState(if (selected) scheme.primaryContainer else Color.Transparent, label = "tab")
  val content by
    animateColorAsState(
      if (selected) scheme.onPrimaryContainer else scheme.onSurface,
      label = "tab content",
    )
  Surface(
    shape = RoundedCornerShape(BAR_CORNER),
    color = container,
    modifier = Modifier.selectable(selected = selected, onClick = onClick, role = Role.Tab),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        painterResource(tab.icon),
        contentDescription = if (selected) null else stringResource(tab.title),
        tint = content,
        modifier = Modifier.size(24.dp),
      )
      AnimatedVisibility(visible = selected) {
        Text(
          stringResource(tab.title),
          style = MaterialTheme.typography.labelLarge,
          color = content,
          modifier = Modifier.padding(start = 8.dp),
        )
      }
    }
  }
}

/* Lists scroll up under the status bar; a fade of the backdrop's base keeps its icons readable. */
@Composable
private fun StatusBarScrim(modifier: Modifier = Modifier) {
  val base = LocalGlassColors.current.base
  Box(
    modifier
      .fillMaxWidth()
      .windowInsetsTopHeight(WindowInsets.statusBars)
      .background(Brush.verticalGradient(listOf(base, base.copy(alpha = SCRIM_END))))
  )
}

/* The status bar above the header, and room under the last card for the floating bar. */
@Composable
private fun tabPadding(): PaddingValues {
  val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  return PaddingValues(
    start = GUTTER,
    top = top + GUTTER,
    end = GUTTER,
    bottom = bottom + BAR_SPACE,
  )
}

private val GUTTER = 20.dp
private val BAR_SPACE = 104.dp
private val BAR_CORNER = 32.dp
private const val TAB_BAR_ALPHA = 0.97f
private const val SCRIM_END = 0.6f
private const val MOTION_MS = 300
private const val SLIDE_FRACTION = 6
