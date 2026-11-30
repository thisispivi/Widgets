package dev.pivi.widgets.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import dev.pivi.widgets.R
import dev.pivi.widgets.core.designsystem.GlassCard
import dev.pivi.widgets.core.designsystem.R as DesignR
import dev.pivi.widgets.core.designsystem.SectionLabel

/*
 * Who made the app and what it is made of, as TravelMap's About shows it: the author with their
 * links, the build, the source code and the credits. It credits the project, so a fork still names
 * its author and links the upstream repository.
 */
private val AuthorLinks =
  listOf(
    "https://github.com/thisispivi" to "github.com/thisispivi",
    "https://linktree.pivi.dev" to "linktree.pivi.dev",
  )
private const val SOURCE = "https://github.com/thisispivi/Widgets"
private val Credits =
  listOf(
    R.string.about_credit_open_meteo to "https://open-meteo.com/",
    R.string.about_credit_fluent to "https://github.com/microsoft/fluentui-emoji",
    R.string.about_credit_material to "https://fonts.google.com/icons",
  )

/** The About card at the end of Settings; [avatar] is the author's picture once it has loaded. */
@Composable
internal fun AboutCard(avatar: ImageBitmap?, buildLine: String, modifier: Modifier = Modifier) {
  GlassCard(modifier = modifier.fillMaxWidth()) {
    SectionLabel(stringResource(R.string.about_title))
    Row(
      modifier = Modifier.padding(top = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Avatar(avatar)
      Column(Modifier.padding(start = 16.dp)) {
        Text(stringResource(R.string.about_author), style = MaterialTheme.typography.titleMedium)
        AuthorLinks.forEach { (url, label) -> Link(label, url) }
      }
    }
    HorizontalDivider(Modifier.padding(vertical = 14.dp))
    Fact(R.string.about_version) {
      Text(buildLine, style = MaterialTheme.typography.bodyMedium)
    }
    Fact(R.string.about_source) { Link(stringResource(R.string.about_source_link), SOURCE) }
    Fact(R.string.about_credits) {
      Credits.forEach { (label, url) -> Link(stringResource(label), url) }
    }
  }
}

/*
 * The author's picture on an accent disc (the picture is cut out, with a transparent background),
 * or their initials on it while it loads or offline. Decorative.
 */
@Composable
private fun Avatar(picture: ImageBitmap?) {
  Box(
    Modifier.size(AVATAR).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
    Alignment.Center,
  ) {
    if (picture != null) {
      Image(picture, contentDescription = null, modifier = Modifier.matchParentSize())
    } else {
      Text(
        "AP",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
      )
    }
  }
}

@Composable
private fun Fact(label: Int, value: @Composable () -> Unit) {
  Column(Modifier.padding(bottom = 10.dp)) {
    Text(
      stringResource(label),
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    value()
  }
}

/* A link that opens the browser, with an arrow so it reads as one; 48dp tall for the finger. */
@Composable
private fun Link(text: String, url: String) {
  val uri = LocalUriHandler.current
  val label = stringResource(R.string.about_opens, text)
  Row(
    modifier =
      Modifier.heightIn(min = 48.dp).clickable(onClickLabel = label, role = Role.Button) {
        uri.openUri(url)
      },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(
      text,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.primary,
    )
    Icon(
      painterResource(DesignR.drawable.ic_open_in_new),
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(16.dp),
    )
  }
}

private val AVATAR = 64.dp
