package dev.pivi.widgets.core.designsystem

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource

/** The top bar every screen uses: a title and, below the start screen, a back button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun PiviTopBar(
  title: String,
  modifier: Modifier = Modifier,
  onBack: (() -> Unit)? = null,
  actions: @Composable RowScope.() -> Unit = {},
) {
  TopAppBar(
    modifier = modifier,
    /* Nearly opaque: lists scroll under the bar, and their text must not show through the title. */
    colors =
      TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = BAR_ALPHA)
      ),
    title = { Text(title) },
    navigationIcon = {
      if (onBack != null) {
        IconButton(onClick = onBack) {
          Icon(
            painterResource(R.drawable.ic_arrow_back),
            contentDescription = stringResource(R.string.navigate_back),
          )
        }
      }
    },
    actions = actions,
  )
}

/** The opacity of the app's top and navigation bars over the glass backdrop. */
public const val BAR_ALPHA: Float = 0.94f
