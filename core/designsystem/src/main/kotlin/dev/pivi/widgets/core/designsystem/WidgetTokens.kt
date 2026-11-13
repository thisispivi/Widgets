package dev.pivi.widgets.core.designsystem

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Sizes shared by every widget section, so sections line up without agreeing by hand. */
public object WidgetTokens {
  /** Gap between sections and inside cards. */
  public val gap: Dp = 6.dp

  /** Card corner radius; the widget itself uses the system radius. */
  public val cardRadius: Dp = 16.dp

  /** The smallest touch target the accessibility guidelines allow. */
  public val minTouch: Dp = 48.dp

  /** Body text. */
  public val body: TextUnit = 14.sp

  /** Secondary text: labels, ages, small numbers. */
  public val caption: TextUnit = 12.sp

  /** The clock and the current temperature. */
  public val display: TextUnit = 36.sp
}
