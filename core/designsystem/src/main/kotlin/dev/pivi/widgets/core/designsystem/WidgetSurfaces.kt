package dev.pivi.widgets.core.designsystem

import androidx.compose.runtime.Composable
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.appwidget.CircularProgressIndicator
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics

/** The frosted-glass panel the whole widget sits on. */
public fun GlanceModifier.glassBackground(): GlanceModifier =
  background(ImageProvider(R.drawable.glass_widget))
    .cornerRadius(android.R.dimen.system_app_widget_background_radius)

/**
 * A spinner on a glass card: the first read, or a calendar page that is still loading. It takes the
 * size [modifier] gives it and centers the spinner there, so it fills the calendar's slot but stays
 * small in the header.
 */
@Composable
public fun Loading(modifier: GlanceModifier = GlanceModifier) {
  val description = LocalContext.current.getString(R.string.widget_loading)
  Box(
    modifier =
      modifier
        .background(ImageProvider(R.drawable.glass_card))
        .cornerRadius(CARD_RADIUS)
        .semantics { contentDescription = description }
        .padding(WidgetTokens.gap),
    contentAlignment = Alignment.Center,
  ) {
    CircularProgressIndicator(
      modifier = GlanceModifier.size(WidgetTokens.displayIcon),
      color = GlanceTheme.colors.primary,
    )
  }
}
