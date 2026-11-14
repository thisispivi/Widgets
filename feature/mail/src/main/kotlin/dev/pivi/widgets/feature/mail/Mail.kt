package dev.pivi.widgets.feature.mail

import android.graphics.Bitmap
import androidx.core.text.HtmlCompat
import java.time.Instant
import java.util.Base64
import kotlinx.serialization.Serializable

/**
 * One message as the widget and the reader show it, parsed once from Gmail's response.
 *
 * @property account the linked address it arrived in, which picks the avatar beside it.
 * @property sender the sender's display name, or the address when there is none.
 * @property body the whole text, the plain part when there is one, else the HTML part as text; cut
 *   at [MAX_BODY] characters so one long newsletter cannot fill the app's storage.
 * @property receivedAt when Gmail received it, as epoch milliseconds.
 */
@Serializable
public data class MailMessage(
  val id: String,
  val threadId: String,
  val account: String,
  val sender: String,
  val senderAddress: String,
  val subject: String,
  val snippet: String,
  val body: String,
  val receivedAt: Long,
  val unread: Boolean,
)

/**
 * What the mail widget renders: every linked account's newest messages, newest first.
 *
 * @property avatars each account's Google profile picture, when it has one and it was fetched.
 * @property needsSignIn accounts whose access Google withdrew; the accounts screen links them
 *   again.
 */
public data class MailInbox(
  val messages: List<MailMessage>,
  val avatars: Map<String, Bitmap>,
  val needsSignIn: Set<String> = emptySet(),
) {
  /** Unread messages across every account. */
  val unread: Int
    get() = messages.count { it.unread }
}

/** The persisted messages, by account. */
@Serializable internal data class MailSnapshot(val accounts: Map<String, List<MailMessage>>)

/** Parses at the edge: headers, the readable body and the unread label. */
internal fun GmailMessage.toMessage(account: String): MailMessage {
  val headers = payload?.headers.orEmpty()
  val (name, address) = parseFrom(headers.value("From"))
  return MailMessage(
    id = id,
    threadId = threadId,
    account = account,
    sender = name ?: address,
    senderAddress = address,
    subject = headers.value("Subject"),
    snippet = HtmlCompat.fromHtml(snippet, HtmlCompat.FROM_HTML_MODE_COMPACT).toString(),
    body = (payload?.let(::readableBody) ?: snippet).take(MAX_BODY),
    receivedAt = internalDate.toLongOrNull() ?: 0,
    unread = UNREAD in labelIds,
  )
}

/** `Name <address>` into its parts; a bare address has no name. Quotes around the name go. */
internal fun parseFrom(from: String): Pair<String?, String> {
  val match = FROM.matchEntire(from.trim()) ?: return null to from.trim()
  val name = match.groupValues[1].trim().trim('"').takeIf { it.isNotBlank() }
  return name to match.groupValues[2].trim()
}

/** The plain-text part anywhere in [part]'s tree, else the HTML part rendered as text. */
internal fun readableBody(part: MessagePart): String? =
  part.find("text/plain")?.let(::decode)
    ?: part.find("text/html")?.let(::decode)?.let {
      HtmlCompat.fromHtml(it, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim()
    }

/** When this message arrived. */
public fun MailMessage.received(): Instant = Instant.ofEpochMilli(receivedAt)

private fun MessagePart.find(mime: String): MessagePart? =
  if (mimeType == mime && body?.data != null) this else parts.firstNotNullOfOrNull { it.find(mime) }

/* Gmail sends base64url, sometimes without padding, which the URL decoder accepts as is. */
private fun decode(part: MessagePart): String? =
  part.body?.data?.let { String(Base64.getUrlDecoder().decode(it), Charsets.UTF_8) }

private fun List<Header>.value(name: String): String = firstOrNull {
  it.name.equals(name, ignoreCase = true)
}
  ?.value
  .orEmpty()

private val FROM = Regex("""(.*)<([^>]+)>""")
private const val UNREAD = "UNREAD"

/** The longest body kept per message. */
internal const val MAX_BODY = 20_000
