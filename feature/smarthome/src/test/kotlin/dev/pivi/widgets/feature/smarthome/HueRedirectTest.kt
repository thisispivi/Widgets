package dev.pivi.widgets.feature.smarthome

import androidx.test.core.app.ApplicationProvider
import com.sun.net.httpserver.HttpServer
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.model.HueBridge
import dev.pivi.widgets.core.testing.FakePreferencesDataStore
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HueRedirectTest {
  @Test
  fun `a bridge redirect is rejected without contacting its destination`() = runTest {
    val redirected = AtomicBoolean(false)
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/api/sample/lights/1") { exchange ->
      exchange.responseHeaders.add(
        "Location",
        "http://127.0.0.1:${server.address.port}/destination",
      )
      exchange.sendResponseHeaders(HttpURLConnection.HTTP_MOVED_TEMP, -1)
      exchange.close()
    }
    server.createContext("/destination") { exchange ->
      redirected.set(true)
      val body = """{"state":{"on":true}}""".toByteArray()
      exchange.sendResponseHeaders(HttpURLConnection.HTTP_OK, body.size.toLong())
      exchange.responseBody.use { it.write(body) }
    }
    server.start()
    try {
      val settings = SettingsRepository(FakePreferencesDataStore())
      settings.setHueBridge(HueBridge("127.0.0.1:${server.address.port}", "sample"))
      val control =
        HueBridgeControl(
          ApplicationProvider.getApplicationContext(),
          settings,
          StandardTestDispatcher(testScheduler),
        )

      val result = runCatching { control.isOn("lights:1") }

      assertEquals("Hue HTTP error 302", result.exceptionOrNull()?.message)
      assertFalse(redirected.get())
    } finally {
      server.stop(0)
    }
  }
}
