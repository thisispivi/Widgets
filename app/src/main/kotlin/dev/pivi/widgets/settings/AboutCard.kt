package dev.pivi.widgets.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import dev.pivi.widgets.R
import dev.pivi.widgets.core.designsystem.GlassCard
import dev.pivi.widgets.core.designsystem.IconDisc
import dev.pivi.widgets.core.designsystem.R as DesignR
import dev.pivi.widgets.core.designsystem.SectionLabel
import dev.pivi.widgets.core.designsystem.Tone

/*
 * Who made the app and what it is made of, laid out as QuickSlate's About: the app with its
 * version, the author, the project's links and the credits. It credits the project, so a fork still
 * names its author and links the upstream repository.
 */
private const val REPOSITORY = "https://github.com/thisispivi/Widgets"

private class Link(
  @param:StringRes val name: Int,
  val url: String,
  @param:StringRes val detail: Int? = null,
  @param:DrawableRes val icon: Int? = null,
)

private val Links =
  listOf(
    Link(R.string.about_source, REPOSITORY, icon = DesignR.drawable.ic_code),
    Link(
      R.string.about_github_profile,
      "https://github.com/thisispivi",
      icon = DesignR.drawable.ic_github,
    ),
    Link(
      R.string.about_author_link,
      "https://linktree.pivi.dev/",
      icon = DesignR.drawable.ic_account_circle,
    ),
  )

private val Credits =
  listOf(
    Link(
      R.string.about_credit_open_meteo,
      "https://open-meteo.com/",
      R.string.about_credit_open_meteo_detail,
    ),
    Link(
      R.string.about_credit_fluent,
      "https://github.com/microsoft/fluentui-emoji",
      R.string.about_credit_fluent_detail,
    ),
    Link(
      R.string.about_credit_material,
      "https://fonts.google.com/icons",
      R.string.about_credit_material_detail,
    ),
  )

/**
 * The About section at the end of Settings. [buildLine] starts with the version, which links to its
 * release.
 */
@Composable
internal fun AboutCard(buildLine: String, modifier: Modifier = Modifier) {
  GlassCard(modifier = modifier.fillMaxWidth()) {
    SectionLabel(stringResource(R.string.about_title))
    Hero(buildLine)
    FlowRow(
      modifier = Modifier.padding(top = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Links.forEach { LinkPill(it) }
    }
    SectionLabel(stringResource(R.string.about_credits), Modifier.padding(top = 16.dp))
    Column(
      modifier = Modifier.padding(top = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Credits.forEach { CreditCard(it) }
    }
  }
}

@Composable
private fun Hero(buildLine: String) {
  val colors = MaterialTheme.colorScheme
  Row(
    modifier =
      Modifier.padding(top = 12.dp)
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.large)
        .background(
          Brush.linearGradient(
            listOf(colors.primary.copy(alpha = 0.22f), colors.onSurface.copy(alpha = 0.05f))
          )
        )
        .padding(16.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconDisc(DesignR.drawable.ic_widgets, Tone.Positive, size = 48.dp)
    Column(Modifier.padding(start = 16.dp)) {
      Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
      Version(buildLine)
      Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
          painterResource(R.drawable.author),
          contentDescription = null,
          modifier =
            Modifier.size(32.dp)
              .clip(CircleShape)
              .background(colors.surface)
              .border(1.dp, colors.outlineVariant, CircleShape),
        )
        Text(
          stringResource(R.string.about_made_by, stringResource(R.string.about_author)),
          style = MaterialTheme.typography.bodyMedium,
          color = colors.onSurfaceVariant,
          modifier = Modifier.padding(start = 8.dp),
        )
      }
    }
  }
}

/* The build as a link to the release of its version, over 48dp tall. */
@Composable
private fun Version(buildLine: String) {
  val uri = LocalUriHandler.current
  val url = "$REPOSITORY/releases/tag/${buildLine.substringBefore(' ')}"
  val action = stringResource(R.string.about_opens, buildLine)
  Box(
    modifier =
      Modifier.heightIn(min = 48.dp)
        .clip(MaterialTheme.shapes.medium)
        .clickable { uri.openUri(url) }
        .clearAndSetSemantics {
          contentDescription = buildLine
          role = Role.Button
          onClick(label = action) {
            uri.openUri(url)
            true
          }
        },
    contentAlignment = Alignment.CenterStart,
  ) {
    Text(
      buildLine,
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
    )
  }
}

/* A button read as one link: [description], opening [url] in the browser. */
@Composable
private fun Modifier.opens(url: String, name: String, description: String): Modifier {
  val uri = LocalUriHandler.current
  val action = stringResource(R.string.about_opens, name)
  return clickable { uri.openUri(url) }
    .clearAndSetSemantics {
      contentDescription = description
      role = Role.Button
      onClick(label = action) {
        uri.openUri(url)
        true
      }
    }
}

@Composable
private fun LinkPill(link: Link) {
  val name = stringResource(link.name)
  Row(
    modifier =
      Modifier.heightIn(min = 48.dp)
        .clip(CircleShape)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
        .opens(link.url, name, name)
        .padding(horizontal = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    link.icon?.let {
      Icon(
        painterResource(it),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp),
      )
    }
    Text(
      name,
      style = MaterialTheme.typography.labelLarge,
      modifier = Modifier.padding(start = 8.dp),
    )
  }
}

/* A whole-card target, over 48dp tall. */
@Composable
private fun CreditCard(link: Link) {
  val name = stringResource(link.name)
  val detail = link.detail?.let { stringResource(it) }
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 56.dp)
        .clip(MaterialTheme.shapes.medium)
        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
        .opens(link.url, name, listOfNotNull(name, detail).joinToString(". "))
        .padding(horizontal = 14.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f).padding(end = 12.dp)) {
      Text(name, style = MaterialTheme.typography.titleSmall)
      detail?.let {
        Text(
          it,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    Icon(
      painterResource(DesignR.drawable.ic_open_in_new),
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(18.dp),
    )
  }
}
