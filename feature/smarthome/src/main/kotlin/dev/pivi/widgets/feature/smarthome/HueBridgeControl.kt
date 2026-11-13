package dev.pivi.widgets.feature.smarthome

import dev.pivi.widgets.core.common.IoDispatcher
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.model.HueBridge
import dev.pivi.widgets.core.model.LightDevice
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * A Philips Hue Bridge through its local API, on the home network: no cloud, so a switch takes a
 * fraction of a second. The bridge is found through Philips' discovery service and paired by its
 * link button; the address and the key it issues are kept in settings.
 *
 * The local API is plain HTTP (the bridge's HTTPS certificate does not match its address), which
 * the network security config allows; it never leaves the home network.
 */
internal class HueBridgeControl
@Inject
constructor(
  private val settings: SettingsRepository,
  @param:IoDispatcher private val io: CoroutineDispatcher,
) : LightControl {
  override suspend fun access(): BridgeAccess =
    if (settings.settings.first().hueBridge != null) BridgeAccess.Paired else BridgeAccess.NotPaired

  override suspend fun pair(): Boolean {
    val address =
      settings.settings.first().hueBridge?.address
        ?: discoveredAddress(request("GET", DISCOVERY))
        ?: error("No Hue Bridge on this network")
    val key = pairingKey(request("POST", "http://$address/api", """{"devicetype":"$DEVICE"}"""))
    if (key != null) settings.setHueBridge(HueBridge(address, key))
    return key != null
  }

  override suspend fun devices(): List<LightDevice> =
    parseDevices(api("GET", "lights").jsonObject, api("GET", "groups").jsonObject)

  override suspend fun isOn(id: String): Boolean? {
    val (kind, number) = id.split(":", limit = 2).takeIf { it.size == 2 } ?: return null
    val found = api("GET", "$kind/$number").jsonObject
    return when (kind) {
      LIGHTS -> found["state"]?.jsonObject?.get("on")?.jsonPrimitive?.booleanOrNull
      GROUPS -> found["state"]?.jsonObject?.get("any_on")?.jsonPrimitive?.booleanOrNull
      else -> null
    }
  }

  override suspend fun setOn(id: String, on: Boolean) {
    val (kind, number) = id.split(":", limit = 2)
    val path = if (kind == GROUPS) "groups/$number/action" else "lights/$number/state"
    failure(api("PUT", path, """{"on":$on}"""))?.let { error(it) }
  }

  private suspend fun api(method: String, path: String, body: String? = null): JsonElement {
    val bridge = settings.settings.first().hueBridge ?: error("Not paired with a Hue Bridge")
    val response = request(method, "http://${bridge.address}/api/${bridge.key}/$path", body)
    /* A key the bridge no longer knows: forget it, so onboarding asks to pair again. */
    if (failureType(response) == UNAUTHORIZED) settings.setHueBridge(null)
    failure(response)?.let { error(it) }
    return response
  }

  private suspend fun request(method: String, url: String, body: String? = null): JsonElement =
    withContext(io) {
      val connection = URL(url).openConnection() as HttpURLConnection
      try {
        connection.requestMethod = method
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        if (body != null) {
          connection.doOutput = true
          connection.setRequestProperty("Content-Type", "application/json")
          connection.outputStream.use { it.write(body.toByteArray()) }
        }
        Json.parseToJsonElement(connection.inputStream.bufferedReader().use { it.readText() })
      } finally {
        connection.disconnect()
      }
    }
}

private const val DISCOVERY = "https://discovery.meethue.com"
private const val DEVICE = "pivi_widgets#android"
private const val LIGHTS = "lights"
private const val GROUPS = "groups"
private const val TIMEOUT_MS = 4_000
private const val UNAUTHORIZED = 1
private const val LINK_BUTTON_NOT_PRESSED = 101

/** The first bridge Philips' discovery service saw on this network. */
internal fun discoveredAddress(response: JsonElement): String? =
  (response as? JsonArray)
    ?.firstOrNull()
    ?.jsonObject
    ?.get("internalipaddress")
    ?.jsonPrimitive
    ?.content

/** The key from a pairing answer, or `null` while the link button has not been pressed. */
internal fun pairingKey(response: JsonElement): String? {
  if (failureType(response) == LINK_BUTTON_NOT_PRESSED) return null
  failure(response)?.let { error(it) }
  return response.jsonArray
    .firstNotNullOfOrNull { it.jsonObject["success"]?.jsonObject?.get("username") }
    ?.jsonPrimitive
    ?.content
}

/**
 * Lights, then rooms and zones, by name. A room switches all its lights at once, which is what
 * Google Home shows as "Camera"; ids carry their kind, `lights:3` or `groups:1`.
 */
internal fun parseDevices(lights: JsonObject, groups: JsonObject): List<LightDevice> {
  val rooms =
    groups.entries
      .filter { (_, group) ->
        group.jsonObject["type"]?.jsonPrimitive?.content in setOf("Room", "Zone")
      }
      .map { (number, group) -> LightDevice("$GROUPS:$number", group.name()) }
  val bulbs = lights.entries.map { (number, light) -> LightDevice("$LIGHTS:$number", light.name()) }
  return rooms.sortedBy { it.name } + bulbs.sortedBy { it.name }
}

private fun JsonElement.name(): String = jsonObject["name"]?.jsonPrimitive?.content.orEmpty()

/* The bridge answers errors as 200s with a body like [{"error":{"type":101,...}}]. */
private fun errorObject(response: JsonElement): JsonObject? =
  (response as? JsonArray)?.firstNotNullOfOrNull { it.jsonObject["error"]?.jsonObject }

private fun failureType(response: JsonElement): Int? =
  errorObject(response)?.get("type")?.jsonPrimitive?.int

private fun failure(response: JsonElement): String? =
  errorObject(response)?.let { "Hue Bridge error ${it["type"]?.jsonPrimitive?.content}" }
