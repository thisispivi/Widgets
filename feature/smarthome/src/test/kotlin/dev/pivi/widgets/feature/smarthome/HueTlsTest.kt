package dev.pivi.widgets.feature.smarthome

import androidx.test.core.app.ApplicationProvider
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpsConfigurator
import com.sun.net.httpserver.HttpsServer
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.model.HueBridge
import dev.pivi.widgets.core.testing.FakePreferencesDataStore
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.security.KeyStore
import java.security.cert.X509Certificate
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The bridge as a local HTTPS server with a throwaway certificate from `src/test/resources`:
 * `bridge` and `impostor` both name [BRIDGE_ID] with different keys, `other` names another bridge.
 */
@RunWith(RobolectricTestRunner::class)
class HueTlsTest {
  private val settings = SettingsRepository(FakePreferencesDataStore())
  private val servers = mutableListOf<HttpsServer>()

  @After fun stop() = servers.forEach { it.stop(0) }

  @Test
  fun `pairing pins the key of the bridge discovery named`() = runTest {
    val server = bridge("bridge") { it.reply("""[{"success":{"username":"issued"}}]""") }

    assertTrue(control().pairWith(FoundBridge(server.address(), BRIDGE_ID)))

    assertEquals(
      HueBridge(server.address(), "issued", BRIDGE_ID, pinOf("bridge")),
      settings.settings.first().hueBridge,
    )
  }

  @Test
  fun `pairing refuses a certificate for another bridge id before sending anything`() = runTest {
    val reached = AtomicBoolean(false)
    val server =
      bridge("other") {
        reached.set(true)
        it.reply("""[{"success":{"username":"issued"}}]""")
      }

    assertTrue(
      runCatching { control().pairWith(FoundBridge(server.address(), BRIDGE_ID)) }.isFailure
    )

    assertFalse(reached.get())
    assertNull(settings.settings.first().hueBridge)
  }

  @Test
  fun `a paired bridge answers over TLS`() = runTest {
    val server = bridge("bridge") { it.reply("""{"state":{"on":true}}""") }
    settings.setHueBridge(HueBridge(server.address(), "sample", BRIDGE_ID, pinOf("bridge")))

    assertEquals(true, control().isOn("lights:1"))
  }

  @Test
  fun `another key at the paired address never receives the bridge key`() = runTest {
    val reached = AtomicBoolean(false)
    val server =
      bridge("impostor") {
        reached.set(true)
        it.reply("""{"state":{"on":true}}""")
      }
    settings.setHueBridge(HueBridge(server.address(), "sample", BRIDGE_ID, pinOf("bridge")))

    assertTrue(runCatching { control().isOn("lights:1") }.isFailure)

    assertFalse(reached.get())
  }

  @Test
  fun `a bridge redirect is rejected without contacting its destination`() = runTest {
    val redirected = AtomicBoolean(false)
    lateinit var server: HttpsServer
    server =
      bridge("bridge") { exchange ->
        if (exchange.requestURI.path == "/destination") {
          redirected.set(true)
          exchange.reply("""{"state":{"on":true}}""")
        } else {
          exchange.responseHeaders.add("Location", "https://${server.address()}/destination")
          exchange.sendResponseHeaders(HttpURLConnection.HTTP_MOVED_TEMP, -1)
          exchange.close()
        }
      }
    settings.setHueBridge(HueBridge(server.address(), "sample", BRIDGE_ID, pinOf("bridge")))

    val result = runCatching { control().isOn("lights:1") }

    assertEquals("Hue HTTP error 302", result.exceptionOrNull()?.message)
    assertFalse(redirected.get())
  }

  private fun TestScope.control() =
    HueBridgeControl(
      ApplicationProvider.getApplicationContext(),
      settings,
      HueDiscovery(ApplicationProvider.getApplicationContext()),
      StandardTestDispatcher(testScheduler),
    )

  private fun bridge(certificate: String, handle: (HttpExchange) -> Unit): HttpsServer {
    val keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
    keys.init(store(certificate), PASSWORD)
    val tls = SSLContext.getInstance("TLS").apply { init(keys.keyManagers, null, null) }
    return HttpsServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
      httpsConfigurator = HttpsConfigurator(tls)
      createContext("/") { handle(it) }
      start()
      servers += this
    }
  }

  private fun HttpsServer.address() = "127.0.0.1:${address.port}"

  private fun HttpExchange.reply(json: String) {
    val body = json.toByteArray()
    sendResponseHeaders(HttpURLConnection.HTTP_OK, body.size.toLong())
    responseBody.use { it.write(body) }
  }

  private fun store(name: String): KeyStore =
    KeyStore.getInstance("PKCS12").apply {
      checkNotNull(HueTlsTest::class.java.getResourceAsStream("/$name.p12")).use {
        load(it, PASSWORD)
      }
    }

  private fun pinOf(name: String) = keyPin(store(name).getCertificate("bridge") as X509Certificate)

  private companion object {
    const val BRIDGE_ID = "001788fffe000001"
    val PASSWORD = "testpass".toCharArray()
  }
}
