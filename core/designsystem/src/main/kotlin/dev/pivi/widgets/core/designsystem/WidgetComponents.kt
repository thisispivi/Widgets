package dev.pivi.widgets.core.designsystem

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dev.pivi.widgets.core.model.DeepLinks
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState

/** Body text in the theme's on-surface color. */
@Composable
public fun bodyStyle(bold: Boolean = false): TextStyle =
  TextStyle(
    color = GlanceTheme.colors.onSurface,
    fontSize = WidgetTokens.body,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
  )

/** Secondary text, one step quieter than [bodyStyle]. */
@Composable
public fun captionStyle(): TextStyle =
  TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = WidgetTokens.caption)

/**
 * The tinted, rounded box every section sits in. Click handling comes before the inner padding so
 * the whole card is the touch target.
 */
@Composable
public fun SectionCard(
  modifier: GlanceModifier = GlanceModifier,
  onClick: Action? = null,
  contentDescription: String? = null,
  content: @Composable () -> Unit,
) {
  var card =
    modifier.background(GlanceTheme.colors.surfaceVariant).cornerRadius(WidgetTokens.cardRadius)
  if (onClick != null) card = card.clickable(onClick)
  if (contentDescription != null)
    card = card.semantics { this.contentDescription = contentDescription }
  Box(modifier = card.padding(WidgetTokens.gap), content = content)
}

/** An emoji icon followed by text. The emoji is decorative; describe the row on its container. */
@Composable
public fun IconText(
  icon: String,
  text: String,
  modifier: GlanceModifier = GlanceModifier,
  style: TextStyle = bodyStyle(),
) {
  Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
    Text(text = icon, style = style)
    Spacer(GlanceModifier.width(4.dp))
    Text(text = text, style = style, maxLines = 1)
  }
}

/**
 * A pill that shows an on/off state and toggles it. The label changes with the state too, so the
 * state is not carried by color alone.
 */
@Composable
public fun ToggleChip(
  label: String,
  checked: Boolean,
  onClick: Action?,
  contentDescription: String,
  modifier: GlanceModifier = GlanceModifier,
) {
  val colors = GlanceTheme.colors
  var chip =
    modifier
      .height(WidgetTokens.minTouch)
      .background(if (checked) colors.primary else colors.surfaceVariant)
      .cornerRadius(WidgetTokens.minTouch / 2)
  if (onClick != null) chip = chip.clickable(onClick)
  Box(
    modifier =
      chip.semantics { this.contentDescription = contentDescription }.padding(horizontal = 12.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style =
        TextStyle(
          color = if (checked) colors.onPrimary else colors.onSurfaceVariant,
          fontSize = WidgetTokens.body,
          fontWeight = FontWeight.Medium,
        ),
      maxLines = 1,
    )
  }
}

/** The action that opens onboarding on [section]'s row. */
@Composable
public fun openOnboardingAction(section: Section): Action {
  val context = LocalContext.current
  return actionStartActivity(
    Intent(Intent.ACTION_VIEW, Uri.parse(DeepLinks.onboarding(section)))
      .setPackage(context.packageName)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
  )
}

/** A section that cannot show data until something is set up; tapping it opens the fix. */
@Composable
public fun NeedsSetup(section: Section, modifier: GlanceModifier = GlanceModifier) {
  val label = LocalContext.current.getString(setupLabel(section))
  SectionCard(
    modifier = modifier,
    onClick = openOnboardingAction(section),
    contentDescription = label,
  ) {
    IconText(icon = "⚙", text = label, style = captionStyle())
  }
}

/**
 * Renders [state]: [content] when it is ready and the shared placeholder for the other three
 * states, so every section handles all four the same way.
 */
@Composable
public fun <T> SectionStateContent(
  state: SectionState<T>,
  section: Section,
  modifier: GlanceModifier = GlanceModifier,
  content: @Composable (T) -> Unit,
) {
  when (state) {
    SectionState.Loading ->
      SectionCard(modifier) {
        Text(LocalContext.current.getString(R.string.widget_loading), style = captionStyle())
      }
    is SectionState.NeedsSetup -> NeedsSetup(state.section, modifier)
    is SectionState.Error ->
      SectionCard(
        modifier = modifier,
        onClick = openOnboardingAction(section),
        contentDescription = state.message,
      ) {
        IconText(icon = "⚠", text = state.message, style = captionStyle())
      }
    is SectionState.Ready -> content(state.value)
  }
}

private fun setupLabel(section: Section): Int =
  when (section) {
    Section.Weather -> R.string.widget_setup_weather
    Section.Calendar -> R.string.widget_setup_calendar
    Section.Alarms -> R.string.widget_setup_alarms
    Section.Health -> R.string.widget_setup_health
    Section.Light -> R.string.widget_setup_light
  }
