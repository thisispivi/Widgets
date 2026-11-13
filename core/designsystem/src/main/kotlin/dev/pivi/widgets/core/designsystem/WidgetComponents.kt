package dev.pivi.widgets.core.designsystem

import android.content.Intent
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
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
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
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
 * The frosted, rounded box every section sits in. Click handling comes before the inner padding so
 * the whole card is the touch target.
 */
@Composable
public fun SectionCard(
  modifier: GlanceModifier = GlanceModifier,
  onClick: Action? = null,
  contentDescription: String? = null,
  content: @Composable () -> Unit,
) {
  var card = modifier.background(ImageProvider(R.drawable.glass_card)).cornerRadius(CARD_RADIUS)
  if (onClick != null) card = card.clickable(onClick)
  if (contentDescription != null)
    card = card.semantics { this.contentDescription = contentDescription }
  Box(modifier = card.padding(WidgetTokens.gap), content = content)
}

/**
 * An icon. Material Symbols controls (`ic_settings`, the chevrons) are tinted with a theme role;
 * the colored Fluent Emoji Flat pictures (`ic_w_*`, `ic_h_*`) pass `color = null` and keep their
 * own colors. Decorative: the tappable container carries the description.
 */
@Composable
public fun WidgetIcon(
  @DrawableRes icon: Int,
  modifier: GlanceModifier = GlanceModifier,
  size: Dp = WidgetTokens.icon,
  color: ColorProvider? = GlanceTheme.colors.onSurface,
) {
  Image(
    provider = ImageProvider(icon),
    contentDescription = null,
    colorFilter = color?.let { ColorFilter.tint(it) },
    modifier = modifier.size(size),
  )
}

/**
 * An icon followed by text. The icon is decorative; describe the row on its container. A [colored]
 * icon keeps its own colors instead of taking the text's.
 */
@Composable
public fun IconText(
  @DrawableRes icon: Int,
  text: String,
  modifier: GlanceModifier = GlanceModifier,
  style: TextStyle = bodyStyle(),
  colored: Boolean = false,
) {
  Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
    WidgetIcon(icon, color = if (colored) null else style.color)
    Spacer(GlanceModifier.width(6.dp))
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
  @DrawableRes icon: Int? = null,
) {
  val colors = GlanceTheme.colors
  val content = if (checked) colors.onPrimary else colors.onSurface
  var chip =
    modifier
      .height(WidgetTokens.minTouch)
      .then(
        if (checked) GlanceModifier.background(colors.primary)
        else GlanceModifier.background(ImageProvider(R.drawable.glass_pill))
      )
      .cornerRadius(WidgetTokens.minTouch / 2)
  if (onClick != null) chip = chip.clickable(onClick)
  Box(
    modifier =
      chip.semantics { this.contentDescription = contentDescription }.padding(horizontal = 12.dp),
    contentAlignment = Alignment.Center,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      if (icon != null) {
        WidgetIcon(icon, color = null)
        Spacer(GlanceModifier.width(6.dp))
      }
      Text(
        text = label,
        style =
          TextStyle(
            color = content,
            fontSize = WidgetTokens.body,
            fontWeight = FontWeight.Medium,
          ),
        maxLines = 1,
      )
    }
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
    IconText(icon = R.drawable.ic_settings, text = label, style = captionStyle())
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
    SectionState.Loading -> Loading(modifier)
    is SectionState.NeedsSetup -> NeedsSetup(state.section, modifier)
    is SectionState.Error ->
      SectionCard(
        modifier = modifier,
        onClick = openOnboardingAction(section),
        contentDescription = state.message,
      ) {
        IconText(icon = R.drawable.ic_warning, text = state.message, style = captionStyle())
      }
    is SectionState.Ready -> content(state.value)
  }
}

private fun setupLabel(section: Section): Int =
  when (section) {
    Section.Weather -> R.string.widget_setup_weather
    Section.Calendar -> R.string.widget_setup_calendar
    Section.Health -> R.string.widget_setup_health
    Section.Light -> R.string.widget_setup_light
  }

/* Matches the radius in `glass_card.xml`, so the clip follows the drawn rim. */
internal val CARD_RADIUS = 18.dp
