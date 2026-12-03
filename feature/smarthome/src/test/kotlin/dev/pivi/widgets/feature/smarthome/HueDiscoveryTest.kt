package dev.pivi.widgets.feature.smarthome

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HueDiscoveryTest {
  private var stops = 0

  @Test
  fun `a found bridge stops the search once`() = runTest {
    val found =
      firstWithin<String, Unit>(
        5_000,
        start = { report ->
          report("192.168.1.57")
          report("192.168.1.58")
        },
        stop = { stops++ },
      )
    assertEquals("192.168.1.57", found)
    assertEquals(1, stops)
  }

  @Test
  fun `a search that finds nothing stops once at the timeout`() = runTest {
    assertNull(firstWithin<String, Unit>(5_000, start = {}, stop = { stops++ }))
    assertEquals(1, stops)
  }

  @Test
  fun `a cancelled search stops once`() = runTest {
    val search =
      launch(start = CoroutineStart.UNDISPATCHED) {
        firstWithin<String, Unit>(5_000, start = {}, stop = { stops++ })
      }
    runCurrent()
    search.cancel()
    search.join()
    assertEquals(1, stops)
  }

  @Test
  fun `a search that could not start is not stopped`() = runTest {
    val failed = runCatching {
      firstWithin<String, Unit>(5_000, start = { error("busy") }, stop = { stops++ })
    }
    assertEquals("busy", failed.exceptionOrNull()?.message)
    assertEquals(0, stops)
  }

  @Test
  fun `the cloud answer gives the first bridge's address and id`() {
    val response =
      Json.parseToJsonElement(
        """[{"id":"ecb5fafffe096a2a","internalipaddress":"192.168.1.57","port":443}]"""
      )
    assertEquals(FoundBridge("192.168.1.57", "ecb5fafffe096a2a"), discoveredBridge(response))
    assertNull(discoveredBridge(Json.parseToJsonElement("[]")))
    assertNull(discoveredBridge(Json.parseToJsonElement("""[{"internalipaddress":"1.2.3.4"}]""")))
  }
}
