package dev.pivi.widgets.feature.smarthome

import android.annotation.SuppressLint
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.Base64
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.X509TrustManager

/**
 * Who a TLS connection to the Hue Bridge must reach: the bridge with [id], showing the certificate
 * key [pin] it showed at pairing. While pairing [pin] is `null`, and the key the bridge shows is
 * kept in [seenPin] to be pinned.
 *
 * The bridge's certificate names its bridge id rather than its address, and it chains to a Signify
 * root that is neither sent nor published for every model (older bridges and the Bridge Pro use
 * their own). So the common name is checked against the id discovery announced, and the key is
 * trusted on first use and pinned: a device that later takes over the bridge's address cannot read
 * the key or switch the lights. The first pairing still trusts the home network once.
 */
internal class BridgeIdentity(private val id: String, private val pin: String?) {
  /** The certificate key the bridge showed on the last handshake, as [HueBridge.pin] stores it. */
  @Volatile
  var seenPin: String? = null
    private set

  /*
   * Lint warns about any custom trust manager because most disable validation. This one is
   * stricter than the platform's: it accepts one pinned key, and the verifier checks the bridge id.
   */
  @SuppressLint("CustomX509TrustManager")
  private val trust =
    object : X509TrustManager {
      /* Expiry is not checked: the pinned key is the identity, and a bridge keeps its certificate. */
      override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        val leaf = chain?.firstOrNull() ?: throw CertificateException("No bridge certificate")
        val key = keyPin(leaf)
        if (pin != null && key != pin) throw CertificateException("Not the paired Hue Bridge")
        seenPin = key
      }

      override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) =
        throw CertificateException("The app is never the server")

      override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }

  /** Sockets that accept only this bridge's key. */
  val socketFactory: SSLSocketFactory =
    SSLContext.getInstance("TLS").apply { init(null, arrayOf(trust), null) }.socketFactory

  /** Accepts the connection only when the certificate names this bridge's id. */
  val hostnameVerifier: HostnameVerifier = HostnameVerifier { _, session ->
    val leaf = session.peerCertificates.firstOrNull() as? X509Certificate
    leaf?.let(::commonName).equals(id, ignoreCase = true)
  }
}

/** The SHA-256 of [certificate]'s public key, Base64: what a pairing pins. */
internal fun keyPin(certificate: X509Certificate): String =
  Base64.getEncoder()
    .encodeToString(MessageDigest.getInstance("SHA-256").digest(certificate.publicKey.encoded))

/* A bridge id is hex, so the RFC 2253 name needs no unescaping; javax.naming is not on Android. */
private val CommonName = Regex("(?:^|,)CN=([0-9A-Za-z]+)(?:,|$)")

private fun commonName(certificate: X509Certificate): String? =
  CommonName.find(certificate.subjectX500Principal.name)?.groupValues?.get(1)
