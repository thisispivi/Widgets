package dev.pivi.widgets.feature.mail

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import dev.pivi.widgets.core.common.launchIntentFor
import dev.pivi.widgets.core.designsystem.R as DesignR
import dev.pivi.widgets.core.designsystem.SectionStateContent
import dev.pivi.widgets.core.designsystem.WidgetIcon
import dev.pivi.widgets.core.designsystem.WidgetTokens
import dev.pivi.widgets.core.designsystem.captionStyle
import dev.pivi.widgets.core.designsystem.widgetTextStyle
import dev.pivi.widgets.core.model.DeepLinks
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The inbox like Gmail's widget: a header with the unread count and a compose button, then a
 * scrolling list of messages, each with the avatar of the account it arrived in, so mail from
 * different accounts is told apart at a glance. Tapping a message opens it whole in the app.
 *
 * @param clock the injected clock: "today" and the zone message times are shown in.
 */
@Composable
public fun MailSection(
  state: SectionState<MailInbox>,
  clock: Clock,
  modifier: GlanceModifier = GlanceModifier,
) {
  SectionStateContent(state, Section.Mail, modifier) { inbox ->
    val context = LocalContext.current
    Column(modifier = modifier) {
      Header(inbox)
      if (inbox.messages.isEmpty()) {
        Text(
          text = context.getString(R.string.mail_empty),
          style = captionStyle(),
          modifier = GlanceModifier.padding(top = 8.dp),
        )
      }
      LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
        items(inbox.messages, itemId = { it.id.hashCode().toLong() }) { message ->
          MessageRow(message, inbox.avatars[message.account], clock)
        }
      }
    }
  }
}

@Composable
private fun Header(inbox: MailInbox) {
  val context = LocalContext.current
  val title =
    if (inbox.unread > 0)
      context.resources.getQuantityString(R.plurals.mail_title_unread, inbox.unread, inbox.unread)
    else context.getString(R.string.mail_title)
  val compose = context.getString(R.string.mail_compose)
  Row(
    modifier = GlanceModifier.fillMaxWidth().padding(bottom = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      style = widgetTextStyle(WidgetTokens.title, fontWeight = FontWeight.Bold),
      modifier =
        GlanceModifier.defaultWeight().clickable(openGmail(context)).semantics {
          contentDescription = context.getString(R.string.mail_open_gmail)
        },
      maxLines = 1,
    )
    if (inbox.needsSignIn.isNotEmpty()) {
      WidgetIcon(
        DesignR.drawable.ic_warning,
        color = GlanceTheme.colors.error,
      )
    }
    Box(
      modifier =
        GlanceModifier.size(WidgetTokens.minTouch).clickable(composeMail()).semantics {
          contentDescription = compose
        },
      contentAlignment = Alignment.Center,
    ) {
      WidgetIcon(R.drawable.ic_edit, color = GlanceTheme.colors.primary)
    }
  }
}

@Composable
private fun MessageRow(message: MailMessage, avatar: Bitmap?, clock: Clock) {
  val context = LocalContext.current
  val time = time(message.received(), clock)
  val description =
    context.getString(
      if (message.unread) R.string.mail_item_unread else R.string.mail_item,
      message.sender,
      message.subject,
      message.account,
    )
  val weight = if (message.unread) FontWeight.Bold else FontWeight.Normal
  Row(
    modifier =
      GlanceModifier.fillMaxWidth()
        .padding(vertical = 6.dp)
        .clickable(openMessage(context, message))
        .semantics { contentDescription = description },
    verticalAlignment = Alignment.Top,
  ) {
    Avatar(message.account, avatar)
    Spacer(GlanceModifier.width(10.dp))
    Column(modifier = GlanceModifier.defaultWeight()) {
      Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = message.sender,
          style = widgetTextStyle(WidgetTokens.caption, fontWeight = weight),
          modifier = GlanceModifier.defaultWeight(),
          maxLines = 1,
        )
        Text(text = time, style = captionStyle(), maxLines = 1)
      }
      Text(
        text = message.subject,
        style = widgetTextStyle(WidgetTokens.caption, fontWeight = weight),
        maxLines = 1,
      )
      Text(text = message.snippet, style = captionStyle(), maxLines = 2)
    }
  }
}

/* The receiving account's picture, or its initial on the accent when it has none. */
@Composable
private fun Avatar(account: String, picture: Bitmap?) {
  val size = AVATAR
  if (picture != null) {
    Image(
      provider = ImageProvider(picture),
      contentDescription = null,
      modifier = GlanceModifier.size(size).cornerRadius(size / 2),
    )
  } else {
    Box(
      modifier =
        GlanceModifier.size(size)
          .background(GlanceTheme.colors.primaryContainer)
          .cornerRadius(size / 2),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = account.take(1).uppercase(),
        style =
          widgetTextStyle(
            WidgetTokens.caption,
            color = GlanceTheme.colors.onPrimaryContainer,
            fontWeight = FontWeight.Bold,
          ),
      )
    }
  }
}

/* Today's mail shows its time, older mail its date, as Gmail lists them. */
private fun time(received: Instant, clock: Clock): String {
  val at = received.atZone(clock.zone)
  return if (at.toLocalDate() == LocalDate.now(clock)) {
    at.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
  } else {
    at.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT))
  }
}

private fun openMessage(context: Context, message: MailMessage): Action =
  actionStartActivity(
    Intent(Intent.ACTION_VIEW, DeepLinks.mail(message.id).toUri())
      .setPackage(context.packageName)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
  )

/* A mailto: intent: Gmail, or whichever mail app the owner chose, opens a new message. */
private fun composeMail(): Action =
  actionStartActivity(
    Intent(Intent.ACTION_SENDTO, "mailto:".toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  )

/** Opens the Gmail app, or Gmail on the web without it. */
internal fun gmailIntent(context: Context): Intent =
  (context.launchIntentFor(GMAIL) ?: Intent(Intent.ACTION_VIEW, GMAIL_WEB.toUri())).addFlags(
    Intent.FLAG_ACTIVITY_NEW_TASK
  )

private fun openGmail(context: Context): Action = actionStartActivity(gmailIntent(context))

private const val GMAIL = "com.google.android.gm"
private const val GMAIL_WEB = "https://mail.google.com/"
private val AVATAR = 32.dp
