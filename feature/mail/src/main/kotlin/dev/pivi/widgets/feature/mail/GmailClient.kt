package dev.pivi.widgets.feature.mail

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json

/** The Gmail API and Google's user info, read with an account's access token. */
internal class GmailClient(private val http: HttpClient) {
  /** The newest [count] inbox messages, newest first, each with its whole body. */
  suspend fun inbox(token: String, count: Int): List<GmailMessage> = coroutineScope {
    val ids =
      http
        .get("$GMAIL/messages") {
          bearerAuth(token)
          parameter("labelIds", "INBOX")
          parameter("maxResults", count)
        }
        .body<MessageList>()
        .messages
        .orEmpty()
    /* One request per message; ten in parallel are well inside Gmail's per-user quota. */
    ids
      .map { ref ->
        async {
          http
            .get("$GMAIL/messages/${ref.id}") {
              bearerAuth(token)
              parameter("format", "full")
            }
            .body<GmailMessage>()
        }
      }
      .awaitAll()
  }

  /** The account's profile picture, small enough for an avatar; `null` when it has none. */
  suspend fun avatar(token: String): ByteArray? {
    val url = http.get(USER_INFO) { bearerAuth(token) }.body<UserInfo>().picture ?: return null
    /* Google's image URLs take a size suffix; 96px covers the widget's avatars at any density. */
    return http.get(url.substringBefore('=') + AVATAR_SIZE).body<ByteArray>()
  }

  private companion object {
    const val GMAIL = "https://gmail.googleapis.com/gmail/v1/users/me"
    const val USER_INFO = "https://www.googleapis.com/oauth2/v3/userinfo"
    const val AVATAR_SIZE = "=s96-c"
  }
}

/** Client settings shared by the app's client and the tests' mock client. */
internal fun HttpClientConfig<*>.gmailDefaults() {
  expectSuccess = true
  install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
  install(HttpTimeout) { requestTimeoutMillis = TIMEOUT_MS }
}

private const val TIMEOUT_MS = 20_000L
