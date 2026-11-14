package dev.pivi.widgets.feature.mail

import android.accounts.Account
import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine

/** One account's read: its messages and picture, or Google asking the owner to allow it again. */
internal sealed interface MailFetch {
  /** The newest messages, and the picture when it was asked for and exists. */
  data class Read(val messages: List<MailMessage>, val avatar: ByteArray?) : MailFetch

  /** The access was withdrawn or expired; only the owner can grant it again. */
  data object NeedsSignIn : MailFetch
}

/** Where mail comes from. An interface for the tests' fake; the app uses [GmailSource]. */
internal interface MailSource {
  /** Shows Google's consent for reading [address]'s mail from [activity]; `true` once allowed. */
  suspend fun authorize(activity: Activity, address: String): Boolean

  /** The newest [count] inbox messages of [address], and its picture when [withAvatar]. */
  suspend fun fetch(address: String, count: Int, withAvatar: Boolean): MailFetch
}

/**
 * Gmail through Google's authorization API: read-only mail access and the profile picture, for the
 * account the owner picked. Google keeps the grant; asking again later returns a fresh token
 * without a screen, or asks for consent when the grant is gone.
 */
internal class GmailSource
@Inject
constructor(
  @param:ApplicationContext private val context: Context,
  private val client: GmailClient,
) : MailSource {
  override suspend fun authorize(activity: Activity, address: String): Boolean {
    val result = Identity.getAuthorizationClient(activity).authorize(request(address)).await()
    val intent = result.pendingIntent
    val registry = (activity as? ComponentActivity)?.activityResultRegistry
    return when {
      !result.hasResolution() -> result.accessToken != null
      intent == null || registry == null -> false
      else -> consent(activity, registry, intent)
    }
  }

  /* Google's consent is an activity result, registered directly: the ask comes after onStart. */
  private suspend fun consent(
    activity: Activity,
    registry: ActivityResultRegistry,
    intent: PendingIntent,
  ): Boolean {
    val answered = CompletableDeferred<AuthorizationResult?>()
    val launcher =
      registry.register(REQUEST_KEY, ActivityResultContracts.StartIntentSenderForResult()) {
        /*
         * A refusal (an app Google does not know, a declined consent) is thrown here, on the main
         * thread outside any coroutine, so it is caught here or it crashes the app.
         */
        val result =
          try {
            it.data?.let { data ->
              Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(data)
            }
          } catch (_: ApiException) {
            null
          }
        answered.complete(result)
      }
    return try {
      launcher.launch(IntentSenderRequest.Builder(intent.intentSender).build())
      answered.await()?.accessToken != null
    } finally {
      launcher.unregister()
    }
  }

  override suspend fun fetch(address: String, count: Int, withAvatar: Boolean): MailFetch {
    val result = Identity.getAuthorizationClient(context).authorize(request(address)).await()
    val token = result.accessToken
    if (result.hasResolution() || token == null) return MailFetch.NeedsSignIn
    return MailFetch.Read(
      messages = client.inbox(token, count).map { it.toMessage(address) },
      avatar = if (withAvatar) client.avatar(token) else null,
    )
  }

  private fun request(address: String): AuthorizationRequest =
    AuthorizationRequest.builder()
      .setRequestedScopes(Scopes)
      .setAccount(Account(address, GOOGLE_ACCOUNT))
      .build()

  private companion object {
    const val REQUEST_KEY = "gmail-authorization"
    const val GOOGLE_ACCOUNT = "com.google"

    /* Read-only: the widget never sends, deletes or changes mail. */
    val Scopes =
      listOf(
        Scope("https://www.googleapis.com/auth/gmail.readonly"),
        Scope("https://www.googleapis.com/auth/userinfo.profile"),
      )
  }
}

/* A Play services Task as a suspending call; kotlinx-coroutines-play-services for one call is too much. */
private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
  addOnSuccessListener { continuation.resume(it) }
  addOnFailureListener { continuation.resumeWithException(it) }
  addOnCanceledListener { continuation.cancel() }
}
