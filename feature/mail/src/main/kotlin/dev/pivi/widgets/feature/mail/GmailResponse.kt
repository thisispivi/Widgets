package dev.pivi.widgets.feature.mail

import kotlinx.serialization.Serializable

/* Gmail API and Google user-info responses, limited to the fields the app reads. */

/** `users.messages.list`: the newest message ids; absent, not empty, for an empty inbox. */
@Serializable internal data class MessageList(val messages: List<MessageRef>? = null)

/** One id in [MessageList]. */
@Serializable internal data class MessageRef(val id: String, val threadId: String = "")

/** `users.messages.get` with `format=full`. */
@Serializable
internal data class GmailMessage(
  val id: String,
  val threadId: String = "",
  val labelIds: List<String> = emptyList(),
  val snippet: String = "",
  val internalDate: String = "0",
  val payload: MessagePart? = null,
)

/** A MIME part; a multipart one has [parts], a leaf has [body] data. */
@Serializable
internal data class MessagePart(
  val mimeType: String = "",
  val headers: List<Header> = emptyList(),
  val body: PartBody? = null,
  val parts: List<MessagePart> = emptyList(),
)

/** A message header. */
@Serializable internal data class Header(val name: String, val value: String)

/** A part's content, base64url-encoded; large attachments only have an id, never data. */
@Serializable internal data class PartBody(val data: String? = null)

/** Google's OpenID user info, for the account's picture. */
@Serializable internal data class UserInfo(val picture: String? = null)
