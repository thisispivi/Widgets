package dev.pivi.widgets.feature.smarthome

import dev.pivi.widgets.core.model.LightDevice
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HueBridgeTest {
  @Test
  fun `pairing waits for the link button, then returns the key`() {
    val waiting =
      Json.parseToJsonElement(
        """[{"error":{"type":101,"address":"","description":"link button not pressed"}}]"""
      )
    assertNull(pairingKey(waiting))
    val paired = Json.parseToJsonElement("""[{"success":{"username":"abc123"}}]""")
    assertEquals("abc123", pairingKey(paired))
  }

  @Test(expected = IllegalStateException::class)
  fun `any other pairing error is a failure`() {
    pairingKey(Json.parseToJsonElement("""[{"error":{"type":7,"description":"invalid"}}]"""))
  }

  @Test
  fun `rooms and zones come first, then lights, each by name`() {
    val lights =
      Json.parseToJsonElement(
          """{"2":{"name":"Lamp","state":{"on":true}},"1":{"name":"Desk","state":{"on":false}}}"""
        )
        .jsonObject
    val groups =
      Json.parseToJsonElement(
          """{"1":{"name":"Camera","type":"Room"},"2":{"name":"Upstairs","type":"Zone"},
             "3":{"name":"Hue Sync","type":"Entertainment"}}"""
        )
        .jsonObject
    assertEquals(
      listOf(
        LightDevice("groups:1", "Camera"),
        LightDevice("groups:2", "Upstairs"),
        LightDevice("lights:1", "Desk"),
        LightDevice("lights:2", "Lamp"),
      ),
      parseDevices(lights, groups),
    )
  }

  @Test
  fun `a light id without its kind is not an id`() {
    assertEquals("groups" to "1", parseId("groups:1"))
    assertNull(parseId("3"))
  }
}
