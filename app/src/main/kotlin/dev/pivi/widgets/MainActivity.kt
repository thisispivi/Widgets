package dev.pivi.widgets

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import dev.pivi.widgets.core.designsystem.PiviTheme
import dev.pivi.widgets.onboarding.OnboardingScreen

/**
 * The app's only activity. It opens on onboarding, which is also where the widget sends any section
 * that still needs setup.
 */
@AndroidEntryPoint
public class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent { PiviTheme { OnboardingScreen() } }
  }
}
