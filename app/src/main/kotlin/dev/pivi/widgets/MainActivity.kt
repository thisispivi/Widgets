package dev.pivi.widgets

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import dev.pivi.widgets.core.designsystem.PiviTheme
import dev.pivi.widgets.feature.smarthome.LightRepository
import dev.pivi.widgets.navigation.AppNavHost
import dev.pivi.widgets.refresh.RefreshScheduler
import javax.inject.Inject

/**
 * The app's only activity. It is `singleTask`, so a widget deep link while the app is open arrives
 * here as a new intent and is handed to the nav controller instead of stacking a second copy.
 */
@AndroidEntryPoint
public class MainActivity : ComponentActivity() {
  @Inject internal lateinit var scheduler: RefreshScheduler
  @Inject internal lateinit var light: LightRepository

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    /* The Home APIs permission flow must be registered before the activity starts. */
    light.register(this)
    /* Opening the app is the moment to fetch fresh data; process starts alone are too frequent. */
    scheduler.refreshNow()
    setContent {
      val navController = rememberNavController()
      DisposableEffect(navController) {
        val listener =
          androidx.core.util.Consumer<android.content.Intent> {
            navController.handleDeepLink(it)
          }
        addOnNewIntentListener(listener)
        onDispose { removeOnNewIntentListener(listener) }
      }
      PiviTheme { AppNavHost(navController) }
    }
  }
}
