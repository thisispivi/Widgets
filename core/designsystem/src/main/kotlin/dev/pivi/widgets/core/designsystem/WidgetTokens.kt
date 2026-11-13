package dev.pivi.widgets.core.designsystem

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Sizes shared by every widget section, so sections line up without agreeing by hand. */
public object WidgetTokens {
  /** Gap between sections and inside cards. */
  public val gap: Dp = 8.dp

  /** Icons next to text. */
  public val icon: Dp = 20.dp

  /** The current-weather icon beside the large temperature. */
  public val displayIcon: Dp = 44.dp

  /** The smallest touch target the accessibility guidelines allow. */
  public val minTouch: Dp = 48.dp

  /** Body text. */
  public val body: TextUnit = 16.sp

  /** Section titles, such as the calendar's month. */
  public val title: TextUnit = 20.sp

  /** Secondary text: labels, ages, small numbers. */
  public val caption: TextUnit = 14.sp

  /** Event titles inside the calendar's day cells, where width is the limit. */
  public val tiny: TextUnit = 11.sp

  /** The clock and the current temperature. */
  public val display: TextUnit = 44.sp
}
