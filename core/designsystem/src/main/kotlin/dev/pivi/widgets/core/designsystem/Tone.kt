package dev.pivi.widgets.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** How a status reads: done, needs the owner, or nothing yet. */
public enum class Tone {
  Positive,
  Attention,
  Neutral,
}

/**
 * The container and content colors of a tone, theme roles only: done is the accent's container,
 * attention the error's, neutral the variant's.
 */
@Composable
internal fun Tone.colors(): Pair<Color, Color> {
  val scheme = MaterialTheme.colorScheme
  return when (this) {
    Tone.Positive -> scheme.primaryContainer to scheme.onPrimaryContainer
    Tone.Attention -> scheme.errorContainer to scheme.onErrorContainer
    Tone.Neutral -> scheme.surfaceVariant to scheme.onSurfaceVariant
  }
}
