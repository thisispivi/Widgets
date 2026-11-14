package dev.pivi.widgets.widgets.mail

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.fillMaxSize
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import dev.pivi.widgets.core.designsystem.WidgetStyle
import dev.pivi.widgets.core.designsystem.WidgetStyleTheme
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.feature.mail.MailInbox
import dev.pivi.widgets.feature.mail.MailSection
import dev.pivi.widgets.widgets.WidgetPanel
import dev.pivi.widgets.widgets.currentWidgetStyle
import dev.pivi.widgets.widgets.widgetRepositories
import java.time.Clock
import kotlinx.coroutines.flow.first

/**
 * The inbox of every linked Google account in one scrolling list, each message marked with the
 * avatar of the account it came to; a tap opens the whole message.
 */
public class MailWidget : GlanceAppWidget() {
  override val sizeMode: SizeMode = SizeMode.Exact

  override val previewSizeMode: SizeMode.Responsive = SizeMode.Responsive(setOf(Preview))

  /* Per-instance state only: this widget's style. */
  override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val repositories = context.widgetRepositories()
    /*
     * Read before the first frame: a tap after the session closed starts a new one, and starting
     * every section from Loading flashed spinners over data that was already stored.
     */
    val stateNow = repositories.mail().state.first()
    provideContent {
      val state by repositories.mail().state.collectAsState(stateNow)
      WidgetStyleTheme(currentWidgetStyle()) { MailContent(state, repositories.clock()) }
    }
  }

  /* A single composition without effects, so the inbox is read up front. */
  override suspend fun providePreview(context: Context, widgetCategory: Int) {
    val repositories = context.widgetRepositories()
    val state = repositories.mail().state.first()
    provideContent { WidgetStyleTheme(WidgetStyle()) { MailContent(state, repositories.clock()) } }
  }

  internal companion object {
    /** 4x3 cells, the size it is placed at. */
    val Preview = DpSize(250.dp, 180.dp)
  }
}

/** The inbox filling the panel. */
@Composable
internal fun MailContent(state: SectionState<MailInbox>, clock: Clock) {
  WidgetPanel(padding = 12.dp) { MailSection(state, clock, GlanceModifier.fillMaxSize()) }
}
