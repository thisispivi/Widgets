package dev.pivi.widgets.feature.mail

import android.app.Activity
import androidx.glance.appwidget.testing.unit.GlanceAppWidgetUnitTest
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescription
import androidx.glance.testing.unit.hasContentDescriptionEqualTo
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.datastore.SnapshotStore
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import dev.pivi.widgets.core.testing.FakePreferencesDataStore
import dev.pivi.widgets.core.testing.fixedClock
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.util.Base64
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MailTest {
  private val clock = fixedClock("2026-11-13T09:50")

  @Test
  fun `a multipart message keeps the plain part, the sender's name and the unread label`() {
    val message =
      gmail(
          id = "a",
          from = "\"Ada Lovelace\" <ada@example.com>",
          parts =
            listOf(
              MessagePart("text/html", body = PartBody(encode("<p>Hello <b>you</b></p>"))),
              MessagePart("text/plain", body = PartBody(encode("Hello you\n\nAda"))),
            ),
          labels = listOf("INBOX", "UNREAD"),
        )
        .toMessage("me@gmail.com")
    assertEquals("Ada Lovelace", message.sender)
    assertEquals("ada@example.com", message.senderAddress)
    assertEquals("Hello you\n\nAda", message.body)
    assertTrue(message.unread)
    assertEquals("me@gmail.com", message.account)
  }

  @Test
  fun `an HTML-only message is read as text`() {
    val part = MessagePart("text/html", body = PartBody(encode("<p>Hello <b>you</b></p>")))
    assertEquals("Hello you", readableBody(part))
  }

  @Test
  fun `a bare address is its own sender name`() {
    assertEquals(null to "noreply@example.com", parseFrom("noreply@example.com"))
    assertEquals("Bob" to "bob@example.com", parseFrom("Bob <bob@example.com>"))
  }

  @Test
  fun `the client lists the inbox and reads each message whole`() = runTest {
    val client =
      GmailClient(
        HttpClient(
          MockEngine { request ->
            val body =
              when {
                request.url.encodedPath.endsWith("/messages") ->
                  """{"messages":[{"id":"1","threadId":"t"},{"id":"2","threadId":"t"}]}"""
                else ->
                  """{"id":"${request.url.encodedPath.substringAfterLast('/')}","snippet":"Hi",""" +
                    """"internalDate":"5","payload":{"mimeType":"text/plain","headers":""" +
                    """[{"name":"Subject","value":"Hey"}],"body":{"data":"${encode("Hi")}"}}}"""
              }
            respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
          }
        ) {
          gmailDefaults()
        }
      )
    val inbox = client.inbox("token", count = 10).map { it.toMessage("me@gmail.com") }
    assertEquals(listOf("1", "2"), inbox.map { it.id })
    assertEquals("Hey", inbox.first().subject)
    assertEquals("Hi", inbox.first().body)
  }

  @Test
  fun `linked inboxes merge newest first, and an expired grant keeps the last messages`() =
    runTest {
      val settings = SettingsRepository(FakePreferencesDataStore())
      val source = FakeSource()
      val repository = repository(settings, source)
      assertEquals(SectionState.NeedsSetup(Section.Mail), repository.state.first())

      source.inboxes["a@gmail.com"] = listOf(message("1", "a@gmail.com", receivedAt = 10))
      source.inboxes["b@gmail.com"] = listOf(message("2", "b@gmail.com", receivedAt = 20))
      assertTrue(repository.link(Activity(), "a@gmail.com"))
      assertTrue(repository.link(Activity(), "b@gmail.com"))
      val inbox = (repository.state.first() as SectionState.Ready).value
      assertEquals(listOf("2", "1"), inbox.messages.map { it.id })

      source.expired += "a@gmail.com"
      repository.refresh()
      val after = (repository.state.first() as SectionState.Ready).value
      assertEquals(setOf("a@gmail.com"), after.needsSignIn)
      assertEquals(listOf("2", "1"), after.messages.map { it.id })
    }

  @Test
  fun `unlinking deletes that account's mail`() = runTest {
    val settings = SettingsRepository(FakePreferencesDataStore())
    val source = FakeSource()
    source.inboxes["a@gmail.com"] = listOf(message("1", "a@gmail.com"))
    source.inboxes["b@gmail.com"] = listOf(message("2", "b@gmail.com"))
    val repository = repository(settings, source)
    repository.link(Activity(), "a@gmail.com")
    repository.link(Activity(), "b@gmail.com")

    repository.unlink("a@gmail.com")
    val inbox = (repository.state.first() as SectionState.Ready).value
    assertEquals(listOf("2"), inbox.messages.map { it.id })
    assertNull(repository.message("1").first())
  }

  @Test
  fun `a declined consent links nothing`() = runTest {
    val settings = SettingsRepository(FakePreferencesDataStore())
    val repository = repository(settings, FakeSource(allow = false))
    assertTrue(!repository.link(Activity(), "a@gmail.com"))
    assertEquals(emptySet<String>(), settings.settings.first().mailAccounts)
  }

  @Test
  fun `the section renders all four states`() {
    render(SectionState.Loading) { onNode(hasContentDescriptionEqualTo("Loading…")).assertExists() }
    render(SectionState.NeedsSetup(Section.Mail)) {
      onNode(hasContentDescriptionEqualTo("Link a Google account")).assertExists()
    }
    render(SectionState.Error("Couldn't reach Gmail")) {
      onNode(hasText("Couldn't reach Gmail")).assertExists()
    }
    val inbox =
      MailInbox(
        listOf(message("1", "me@gmail.com", unread = true), message("2", "work@gmail.com")),
        avatars = emptyMap(),
      )
    render(SectionState.Ready(inbox)) {
      onNode(hasText("Inbox · 1 unread")).assertExists()
      onNode(hasContentDescription("to work@gmail.com")).assertExists()
      onNode(hasContentDescriptionEqualTo("Write an email")).assertExists()
    }
  }

  private class FakeSource(private val allow: Boolean = true) : MailSource {
    val inboxes = mutableMapOf<String, List<MailMessage>>()
    val expired = mutableSetOf<String>()

    override suspend fun authorize(activity: Activity, address: String): Boolean = allow

    override suspend fun fetch(address: String, count: Int, withAvatar: Boolean): MailFetch =
      if (address in expired) MailFetch.NeedsSignIn
      else MailFetch.Read(inboxes[address].orEmpty(), avatar = null)
  }

  private fun repository(settings: SettingsRepository, source: MailSource) =
    MailRepository(
      ApplicationProvider.getApplicationContext(),
      source,
      settings,
      SnapshotStore(FakePreferencesDataStore()),
      Dispatchers.Unconfined,
    )

  private fun render(
    state: SectionState<MailInbox>,
    assertions: GlanceAppWidgetUnitTest.() -> Unit,
  ) =
    runGlanceAppWidgetUnitTest(timeout = 10.seconds) {
      setContext(ApplicationProvider.getApplicationContext())
      provideComposable { MailSection(state, clock) }
      assertions()
    }

  private fun message(
    id: String,
    account: String,
    receivedAt: Long = 0,
    unread: Boolean = false,
  ) =
    MailMessage(
      id,
      id,
      account,
      "Ada",
      "ada@example.com",
      "Subject $id",
      "",
      "",
      receivedAt,
      unread,
    )

  private fun gmail(id: String, from: String, parts: List<MessagePart>, labels: List<String>) =
    GmailMessage(
      id = id,
      threadId = id,
      labelIds = labels,
      snippet = "Hello",
      internalDate = "1794559500000",
      payload =
        MessagePart(
          "multipart/alternative",
          headers = listOf(Header("From", from), Header("Subject", "Hello")),
          parts = parts,
        ),
    )

  private fun encode(text: String): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(text.toByteArray())
}
