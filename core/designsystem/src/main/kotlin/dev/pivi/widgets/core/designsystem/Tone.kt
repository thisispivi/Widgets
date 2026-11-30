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
 * The container and content colors of a tone, all in the accent's family so the app keeps one
 * color: what needs the owner is the solid accent, what is done its soft container, the rest the
 * neutral variant. The status words say the same, so no state rests on color alone.
 */
@Composable
internal fun Tone.colors(): Pair<Color, Color> {
  val scheme = MaterialTheme.colorScheme
  return when (this) {
    Tone.Positive -> scheme.primaryContainer to scheme.onPrimaryContainer
    Tone.Attention -> scheme.primary to scheme.onPrimary
    Tone.Neutral -> scheme.surfaceVariant to scheme.onSurfaceVariant
  }
}
