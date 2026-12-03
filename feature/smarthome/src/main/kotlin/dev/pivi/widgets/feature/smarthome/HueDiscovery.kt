package dev.pivi.widgets.feature.smarthome

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A bridge as discovery announced it: where it answers, and the id its certificate must name. */
internal data class FoundBridge(val address: String, val id: String)

/** Finds the Hue Bridge on the home network over mDNS (`_hue._tcp`); no internet needed. */
internal class HueDiscovery @Inject constructor(@param:ApplicationContext context: Context) {
  private val nsd = context.getSystemService(NsdManager::class.java)

  /** The first bridge that answers within five seconds, or `null`. */
  suspend fun onNetwork(): FoundBridge? =
    firstWithin(
      MDNS_TIMEOUT_MS,
      start = { report ->
        Listener(report).also { nsd.discoverServices(MDNS_TYPE, NsdManager.PROTOCOL_DNS_SD, it) }
      },
      /* A discovery that never started has no listener registered to stop. */
      stop = { if (it.started) runCatching { nsd.stopServiceDiscovery(it) } },
    )

  private inner class Listener(private val report: (FoundBridge?) -> Unit) :
    NsdManager.DiscoveryListener {
    @Volatile var started = true

    override fun onServiceFound(service: NsdServiceInfo) {
      @Suppress("DEPRECATION") /* registerServiceInfoCallback is API 34; minSdk is 33. */
      nsd.resolveService(
        service,
        object : NsdManager.ResolveListener {
          override fun onServiceResolved(resolved: NsdServiceInfo) {
            @Suppress("DEPRECATION") /* hostAddresses is API 34 too. */
            val address = resolved.host?.hostAddress
            val id = resolved.attributes[BRIDGE_ID]?.decodeToString()
            if (address != null && id != null) report(FoundBridge(address, id))
          }

          override fun onResolveFailed(service: NsdServiceInfo, errorCode: Int) = Unit
        },
      )
    }

    override fun onStartDiscoveryFailed(type: String, errorCode: Int) {
      started = false
      report(null)
    }

    override fun onDiscoveryStarted(type: String) = Unit

    override fun onServiceLost(service: NsdServiceInfo) = Unit

    override fun onDiscoveryStopped(type: String) = Unit

    override fun onStopDiscoveryFailed(type: String, errorCode: Int) = Unit
  }
}

/**
 * The first value a search reports within [timeoutMs], or `null`. [start] begins the search and
 * returns its handle; once it has returned, [stop] gets that handle exactly once: after a value,
 * after the timeout, or when the caller is cancelled. Reports after the first, which callbacks on
 * other threads may still send, are ignored.
 */
internal suspend fun <T : Any, S> firstWithin(
  timeoutMs: Long,
  start: (report: (T?) -> Unit) -> S,
  stop: (S) -> Unit,
): T? {
  val first = CompletableDeferred<T?>()
  val search = start { first.complete(it) }
  try {
    return withTimeoutOrNull(timeoutMs) { first.await() }
  } finally {
    stop(search)
  }
}

/** The first bridge Philips' discovery service saw on this network. */
internal fun discoveredBridge(response: JsonElement): FoundBridge? {
  val bridge = (response as? JsonArray)?.firstOrNull()?.jsonObject ?: return null
  val address = bridge["internalipaddress"]?.jsonPrimitive?.content ?: return null
  val id = bridge["id"]?.jsonPrimitive?.content ?: return null
  return FoundBridge(address, id)
}

/** The Hue cloud's list of bridges it has seen on the caller's public address. */
internal const val DISCOVERY: String = "https://discovery.meethue.com"

private const val MDNS_TYPE = "_hue._tcp"
private const val MDNS_TIMEOUT_MS = 5_000L
private const val BRIDGE_ID = "bridgeid"
