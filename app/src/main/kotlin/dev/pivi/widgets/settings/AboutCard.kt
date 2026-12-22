package dev.pivi.widgets.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
    Link(R.string.about_source, REPOSITORY, icon = DesignR.drawable.ic_widgets),
    Link(
      R.string.about_github_profile,
      "https://github.com/thisispivi",
      icon = DesignR.drawable.ic_account_circle,
    ),
    Link(
      R.string.about_author_link,
      "https://linktree.pivi.dev/",
      icon = DesignR.drawable.ic_open_in_new,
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
    Row(
      modifier = Modifier.padding(top = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconDisc(DesignR.drawable.ic_widgets, Tone.Positive, size = 48.dp)
      Column(Modifier.padding(start = 12.dp)) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
        Version(buildLine)
      }
    }
    Row(
      modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Image(
        painterResource(R.drawable.author),
        contentDescription = null,
        modifier = Modifier.size(28.dp).clip(CircleShape),
      )
      Text(
        stringResource(R.string.about_made_by, stringResource(R.string.about_author)),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(start = 8.dp),
      )
    }
    Links.forEach { LinkRow(it) }
    SectionLabel(stringResource(R.string.about_credits), Modifier.padding(top = 12.dp))
    Credits.forEach { LinkRow(it) }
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

/* A whole-row target, over 48dp tall, that opens [link] in the browser; read as one link. */
@Composable
private fun LinkRow(link: Link) {
  val uri = LocalUriHandler.current
  val name = stringResource(link.name)
  val detail = link.detail?.let { stringResource(it) }
  val action = stringResource(R.string.about_opens, name)
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 56.dp)
        .clip(MaterialTheme.shapes.medium)
        .clickable { uri.openUri(link.url) }
        .clearAndSetSemantics {
          contentDescription = listOfNotNull(name, detail).joinToString(". ")
          role = Role.Button
          onClick(label = action) {
            uri.openUri(link.url)
            true
          }
        }
        .padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    link.icon?.let { IconDisc(it, Tone.Neutral, size = 40.dp) }
    Column(Modifier.weight(1f).padding(horizontal = if (link.icon == null) 0.dp else 12.dp)) {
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
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(18.dp),
    )
  }
}
