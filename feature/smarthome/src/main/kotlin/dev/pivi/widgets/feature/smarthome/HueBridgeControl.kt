package dev.pivi.widgets.feature.smarthome

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.core.common.IoDispatcher
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.model.HueBridge
import dev.pivi.widgets.core.model.LightDevice
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.HttpsURLConnection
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
 * fraction of a second. The bridge is found through mDNS, with Philips' discovery service as a
 * fallback, and paired by its link button; its address, id, certificate key and the application key
 * it issues are kept in settings.
 *
 * Every request is HTTPS to the bridge [BridgeIdentity] pins, so the application key, which travels
 * in the URL path, never crosses the network in cleartext. Bridges without HTTPS (the first, round
 * model, unsupported by Philips since 2020) cannot be paired.
 */
@Singleton
internal class HueBridgeControl
@Inject
constructor(
  @param:ApplicationContext private val context: Context,
  private val settings: SettingsRepository,
  private val discovery: HueDiscovery,
  @param:IoDispatcher private val io: CoroutineDispatcher,
) : LightControl {
  /* Found once per process: pairing retries every second, and Philips rate-limits discovery. */
  @Volatile private var found: FoundBridge? = null

  override suspend fun access(): BridgeAccess =
    when {
      !localNetworkAllowed(context) -> BridgeAccess.NoLocalNetwork
      settings.settings.first().hueBridge != null -> BridgeAccess.Paired
      else -> BridgeAccess.NotPaired
    }

  override suspend fun pair(): Boolean {
    val paired = settings.settings.first().hueBridge
    val bridge =
      paired?.let { FoundBridge(it.address, it.id) }
        ?: found
        ?: (discovery.onNetwork() ?: discoveredBridge(request("GET", DISCOVERY)))?.also {
          found = it
        }
        ?: error("No Hue Bridge on this network")
    return pairWith(bridge, paired?.pin)
  }

  /**
   * Asks [bridge] for an application key over TLS, pinning the certificate key it shows unless
   * [pin] already names the one it must show; `false` while its link button has not been pressed.
   */
  suspend fun pairWith(bridge: FoundBridge, pin: String? = null): Boolean {
    val identity = BridgeIdentity(bridge.id, pin)
    val key =
      pairingKey(
        request("POST", "https://${bridge.address}/api", """{"devicetype":"$DEVICE"}""", identity)
      ) ?: return false
    val shown = checkNotNull(identity.seenPin) { "No certificate from the Hue Bridge" }
    settings.setHueBridge(HueBridge(bridge.address, key, bridge.id, shown))
    return true
  }

  override suspend fun devices(): List<LightDevice> =
    parseDevices(api("GET", "lights").jsonObject, api("GET", "groups").jsonObject)

  override suspend fun isOn(id: String): Boolean? {
    val (kind, number) = parseId(id) ?: return null
    val found = api("GET", "$kind/$number").jsonObject
    return when (kind) {
      LIGHTS -> found["state"]?.jsonObject?.get("on")?.jsonPrimitive?.booleanOrNull
      GROUPS -> found["state"]?.jsonObject?.get("any_on")?.jsonPrimitive?.booleanOrNull
      else -> null
    }
  }

  override suspend fun setOn(id: String, on: Boolean) {
    val (kind, number) = parseId(id) ?: error("Not a Hue light id: $id")
    val path = if (kind == GROUPS) "groups/$number/action" else "lights/$number/state"
    failure(api("PUT", path, """{"on":$on}"""))?.let { error(it) }
  }

  private suspend fun api(method: String, path: String, body: String? = null): JsonElement {
    val bridge = settings.settings.first().hueBridge ?: error("Not paired with a Hue Bridge")
    val response =
      try {
        bridgeRequest(bridge, method, path, body)
      } catch (unreachable: IOException) {
        /* The router may have given the bridge a new address. Discovery is unauthenticated, but the
         * pin still proves the bridge at the new address is ours, so the address is saved only
         * after a request to it succeeds. */
        val moved =
          discovery.onNetwork()?.takeIf { it.id == bridge.id && it.address != bridge.address }
            ?: throw unreachable
        val updated = bridge.copy(address = moved.address)
        bridgeRequest(updated, method, path, body).also { settings.setHueBridge(updated) }
      }
    /* A key the bridge no longer knows: forget it, so the accounts screen asks to pair again. */
    if (failureType(response) == UNAUTHORIZED) settings.setHueBridge(null)
    failure(response)?.let { error(it) }
    return response
  }

  private suspend fun bridgeRequest(
    bridge: HueBridge,
    method: String,
    path: String,
    body: String?,
  ): JsonElement =
    request(
      method,
      "https://${bridge.address}/api/${bridge.key}/$path",
      body,
      BridgeIdentity(bridge.id, bridge.pin),
    )

  /* [bridge] is null only for Philips' discovery service, which has a public certificate. */
  private suspend fun request(
    method: String,
    url: String,
    body: String? = null,
    bridge: BridgeIdentity? = null,
  ): JsonElement =
    withContext(io) {
      val connection = URL(url).openConnection() as HttpsURLConnection
      try {
        if (bridge != null) {
          connection.sslSocketFactory = bridge.socketFactory
          connection.hostnameVerifier = bridge.hostnameVerifier
        }
        /* A redirect must not send the bridge key or a pairing request to another endpoint. */
        connection.instanceFollowRedirects = false
        connection.requestMethod = method
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        if (body != null) {
          connection.doOutput = true
          connection.setRequestProperty("Content-Type", "application/json")
          connection.outputStream.use { it.write(body.toByteArray()) }
        }
        val status = connection.responseCode
        check(status in HttpURLConnection.HTTP_OK until HttpURLConnection.HTTP_MULT_CHOICE) {
          "Hue HTTP error $status"
        }
        Json.parseToJsonElement(connection.inputStream.bufferedReader().use { it.readText() })
      } finally {
        connection.disconnect()
      }
    }
}

/** The permission Android 17+ needs before an app may reach the Hue Bridge on the home network. */
public const val LOCAL_NETWORK_PERMISSION: String = "android.permission.ACCESS_LOCAL_NETWORK"

/* Before Android 17 every app may reach the home network. */
private fun localNetworkAllowed(context: Context): Boolean =
  Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN ||
    context.checkSelfPermission(LOCAL_NETWORK_PERMISSION) == PackageManager.PERMISSION_GRANTED

private const val DEVICE = "pivi_widgets#android"
private const val LIGHTS = "lights"
private const val GROUPS = "groups"
private const val TIMEOUT_MS = 4_000
private const val UNAUTHORIZED = 1
private const val LINK_BUTTON_NOT_PRESSED = 101

/** The kind and number of a `lights:3` or `groups:1` id, or `null` for anything else. */
internal fun parseId(id: String): Pair<String, String>? =
  id.split(":", limit = 2).takeIf { it.size == 2 }?.let { (kind, number) -> kind to number }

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
