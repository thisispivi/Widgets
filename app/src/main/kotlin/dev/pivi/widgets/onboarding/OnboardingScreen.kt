package dev.pivi.widgets.onboarding

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.pivi.widgets.R
import dev.pivi.widgets.core.designsystem.PiviTheme

/**
 * One row per widget section with its setup status and the action that fixes it. Sections join as
 * their features land; until then the screen only says what it will hold.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OnboardingScreen(modifier: Modifier = Modifier) {
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = { TopAppBar(title = { Text(stringResource(R.string.onboarding_title)) }) },
  ) { padding ->
    Text(
      text = stringResource(R.string.onboarding_empty),
      modifier = Modifier.padding(padding).padding(16.dp),
      style = MaterialTheme.typography.bodyLarge,
    )
  }
}

/** Renders the screen in the IDE with the device's dynamic colors. */
@Preview
@Composable
private fun OnboardingScreenPreview() {
  PiviTheme { OnboardingScreen() }
}
