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
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.size

/** The frosted-glass panel the whole widget sits on. */
public fun GlanceModifier.glassBackground(): GlanceModifier =
  background(ImageProvider(R.drawable.glass_widget))
    .cornerRadius(android.R.dimen.system_app_widget_background_radius)

/** A spinner in a card: the first read, or a calendar page that is still loading. */
@Composable
public fun Loading(modifier: GlanceModifier = GlanceModifier) {
  val description = LocalContext.current.getString(R.string.widget_loading)
  SectionCard(modifier = modifier, contentDescription = description) {
    Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      CircularProgressIndicator(
        modifier = GlanceModifier.size(WidgetTokens.icon),
        color = GlanceTheme.colors.primary,
      )
    }
  }
}
