package dev.pivi.widgets.feature.health

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.pivi.widgets.core.designsystem.PiviTheme
import dev.pivi.widgets.core.designsystem.PiviTopBar

/**
 * The privacy policy Health Connect opens from its permission screen. Health Connect grants nothing
 * to an app that does not declare one, so this is required, not decorative.
 */
public class HealthRationaleActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    setContent {
      PiviTheme {
        Scaffold(
          modifier = Modifier.fillMaxSize(),
          topBar = {
            PiviTopBar(stringResource(R.string.health_rationale_title), onBack = ::finish)
          },
        ) { padding ->
          Text(
            text = stringResource(R.string.health_rationale_body),
            style = MaterialTheme.typography.bodyLarge,
            modifier =
              Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
          )
        }
      }
    }
  }
}
