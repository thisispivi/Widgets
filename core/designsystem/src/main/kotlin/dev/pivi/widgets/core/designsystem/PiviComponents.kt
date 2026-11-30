package dev.pivi.widgets.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The large title a tab opens with, and a line under it. It scrolls with the content instead of
 * sitting in a bar, so the glass and the cards get the whole screen.
 */
@Composable
public fun ScreenHeader(title: String, subtitle: String, modifier: Modifier = Modifier) {
  Column(modifier = modifier.padding(top = 12.dp, bottom = 8.dp)) {
    Text(
      text = title,
      style = MaterialTheme.typography.displaySmall,
      modifier = Modifier.semantics { heading() },
    )
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(top = 6.dp),
    )
  }
}

/** A group's label inside or above a card, in the accent color. */
@Composable
public fun SectionLabel(text: String, modifier: Modifier = Modifier) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.primary,
    modifier = modifier.semantics { heading() },
  )
}

/** A short status in a rounded label, colored by its [tone]; the words carry the meaning too. */
@Composable
public fun StatusPill(text: String, tone: Tone, modifier: Modifier = Modifier) {
  val (container, content) = tone.colors()
  Text(
    text = text,
    style = MaterialTheme.typography.labelMedium,
    color = content,
    modifier =
      modifier
        .background(container, RoundedCornerShape(PILL_CORNER))
        .padding(horizontal = 10.dp, vertical = 4.dp),
  )
}

/** An icon on a round tinted disc, the leading mark of a row or a card. Decorative. */
@Composable
public fun IconDisc(
  @DrawableRes icon: Int,
  tone: Tone,
  modifier: Modifier = Modifier,
  size: Dp = 44.dp,
) {
  val (container, content) = tone.colors()
  Box(
    modifier = modifier.size(size).background(container, CircleShape),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      painterResource(icon),
      contentDescription = null,
      tint = content,
      modifier = Modifier.size(size / 2),
    )
  }
}

private val PILL_CORNER = 50.dp
