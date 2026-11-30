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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.pivi.widgets.R
import dev.pivi.widgets.core.designsystem.GlassCard
import dev.pivi.widgets.core.designsystem.IconDisc
import dev.pivi.widgets.core.designsystem.R as DesignR
import dev.pivi.widgets.core.designsystem.SectionLabel
import dev.pivi.widgets.core.designsystem.StatusPill
import dev.pivi.widgets.core.designsystem.Tone

/*
 * Who made the app and what it is made of, as TravelMap's About shows it: the author with their
 * links, the build, the source code and the credits. It credits the project, so a fork still names
 * its author and links the upstream repository.
 */
private val AuthorLinks =
  listOf(
    R.string.about_github to "https://github.com/thisispivi",
    R.string.about_linktree to "https://linktree.pivi.dev",
  )

/* One row: what it is, what it covers with its license, and where it lives. */
private class Credit(
  @param:DrawableRes val icon: Int,
  @param:StringRes val name: Int,
  @param:StringRes val detail: Int,
  val url: String,
)

private val Source =
  Credit(
    DesignR.drawable.ic_widgets,
    R.string.about_source_link,
    R.string.about_source_detail,
    "https://github.com/thisispivi/Widgets",
  )
private val Credits =
  listOf(
    Credit(
      DesignR.drawable.ic_thermostat,
      R.string.about_credit_open_meteo,
      R.string.about_credit_open_meteo_detail,
      "https://open-meteo.com/",
    ),
    Credit(
      DesignR.drawable.ic_bulb_on,
      R.string.about_credit_fluent,
      R.string.about_credit_fluent_detail,
      "https://github.com/microsoft/fluentui-emoji",
    ),
    Credit(
      DesignR.drawable.ic_menu_book,
      R.string.about_credit_material,
      R.string.about_credit_material_detail,
      "https://fonts.google.com/icons",
    ),
  )

/**
 * The About section at the end of Settings: the author on top, centered, with their links and this
 * build; the source code and the credits below as rows that open in the browser. [avatar] is the
 * author's picture once it has loaded.
 */
@Composable
internal fun AboutCard(avatar: ImageBitmap?, buildLine: String, modifier: Modifier = Modifier) {
  val uri = LocalUriHandler.current
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
      SectionLabel(stringResource(R.string.about_title))
      Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Avatar(avatar)
        Text(
          stringResource(R.string.about_author),
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.padding(top = 12.dp),
        )
        Text(
          stringResource(R.string.about_tagline),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        Row(
          modifier = Modifier.padding(top = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AuthorLinks.forEach { (label, url) ->
            val name = stringResource(label)
            val action = stringResource(R.string.about_opens, name)
            FilledTonalButton(
              onClick = { uri.openUri(url) },
              modifier =
                Modifier.clearAndSetSemantics {
                  contentDescription = name
                  role = Role.Button
                  onClick(label = action) {
                    uri.openUri(url)
                    true
                  }
                },
            ) {
              Text(name)
              Icon(
                painterResource(DesignR.drawable.ic_open_in_new),
                contentDescription = null,
                modifier = Modifier.padding(start = 6.dp).size(16.dp),
              )
            }
          }
        }
        StatusPill(buildLine, Tone.Neutral, Modifier.padding(top = 14.dp))
      }
    }
    GlassCard(modifier = Modifier.fillMaxWidth()) {
      SectionLabel(stringResource(R.string.about_source))
      CreditRow(Source)
      SectionLabel(stringResource(R.string.about_credits), Modifier.padding(top = 12.dp))
      Credits.forEach { CreditRow(it) }
    }
  }
}

/*
 * The author's picture on an accent disc inside an accent ring (the picture is cut out, with a
 * transparent background), or their initials while it loads or offline. Decorative.
 */
@Composable
private fun Avatar(picture: ImageBitmap?) {
  Box(
    Modifier.size(AVATAR)
      .border(3.dp, MaterialTheme.colorScheme.primary, CircleShape)
      .padding(5.dp)
      .clip(CircleShape)
      .background(MaterialTheme.colorScheme.primaryContainer)
      .clearAndSetSemantics {},
    Alignment.Center,
  ) {
    if (picture != null) {
      Image(picture, contentDescription = null, modifier = Modifier.matchParentSize())
    } else {
      Text(
        "AP",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
      )
    }
  }
}

/* A whole-row target, over 48dp tall, that opens [credit] in the browser; read as one link. */
@Composable
private fun CreditRow(credit: Credit) {
  val uri = LocalUriHandler.current
  val name = stringResource(credit.name)
  val detail = stringResource(credit.detail)
  val action = stringResource(R.string.about_opens, name)
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 56.dp)
        .clip(MaterialTheme.shapes.medium)
        .clickable { uri.openUri(credit.url) }
        .clearAndSetSemantics {
          contentDescription = "$name. $detail"
          role = Role.Button
          onClick(label = action) {
            uri.openUri(credit.url)
            true
          }
        }
        .padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconDisc(credit.icon, Tone.Positive, size = 40.dp)
    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
      Text(name, style = MaterialTheme.typography.titleSmall)
      Text(
        detail,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Icon(
      painterResource(DesignR.drawable.ic_open_in_new),
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(18.dp),
    )
  }
}

private val AVATAR = 96.dp
