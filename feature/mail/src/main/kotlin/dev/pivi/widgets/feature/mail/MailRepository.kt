package dev.pivi.widgets.feature.mail

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.core.common.IoDispatcher
import dev.pivi.widgets.core.common.catchingCancellable
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.datastore.SnapshotStore
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * The inboxes of the Google accounts the owner linked. Each refresh keeps the newest messages of
 * every account and its profile picture on the phone, so the widget reads only what is stored. Mail
 * is personal data: it stays in the app's private storage and is never logged.
 */
@Singleton
public class MailRepository
@Inject
internal constructor(
  @param:ApplicationContext private val context: Context,
  private val source: MailSource,
  private val settings: SettingsRepository,
  private val snapshots: SnapshotStore,
  @param:IoDispatcher private val io: CoroutineDispatcher,
) {
  private val needsSignIn = MutableStateFlow<Set<String>>(emptySet())
  private val failed = MutableStateFlow(false)
  private val avatarsChanged = MutableStateFlow(0)

  /** What the mail widget renders. */
  public val state: Flow<SectionState<MailInbox>> =
    combine(
      settings.settings,
      snapshots.flow(KEY, MailSnapshot.serializer()),
      needsSignIn,
      failed,
      avatarsChanged,
    ) { settings, snapshot, signIn, failed, _ ->
      val accounts = settings.mailAccounts
      when {
        accounts.isEmpty() -> SectionState.NeedsSetup(Section.Mail)
        snapshot != null ->
          SectionState.Ready(
            MailInbox(
              messages =
                accounts
                  .flatMap { snapshot.accounts[it].orEmpty() }
                  .sortedByDescending { it.receivedAt }
                  .take(SHOWN),
              avatars = avatars(accounts),
              needsSignIn = signIn intersect accounts,
            )
          )
        failed -> SectionState.Error(context.getString(R.string.mail_error))
        else -> SectionState.Loading
      }
    }

  /** The linked accounts that Google asks the owner to allow again. */
  public val accountsNeedingSignIn: Flow<Set<String>> = needsSignIn

  /** The stored message with Gmail id [id], for the reader. */
  public fun message(id: String): Flow<MailMessage?> =
    snapshots.flow(KEY, MailSnapshot.serializer()).map { snapshot ->
      snapshot?.accounts?.values?.flatten()?.firstOrNull { it.id == id }
    }

  /** The stored picture of [address], for the reader. */
  public suspend fun avatar(address: String): Bitmap? = avatars(setOf(address))[address]

  /**
   * Asks Google to let the app read [address]'s mail from [activity], then links the account and
   * reads it. `false` when the owner declined or the app is not registered with Google.
   */
  public suspend fun link(activity: Activity, address: String): Boolean {
    val allowed = catchingCancellable {
      source.authorize(activity, address)
    }
      .onFailure(::logFailure)
      .getOrDefault(false)
    if (!allowed) return false
    needsSignIn.update { it - address }
    settings.addMailAccount(address)
    refresh()
    return true
  }

  /** Unlinks [address]: its messages and picture are deleted from the phone. */
  public suspend fun unlink(address: String) {
    settings.removeMailAccount(address)
    needsSignIn.update { it - address }
    val snapshot = snapshots.flow(KEY, MailSnapshot.serializer()).first()
    if (snapshot != null) {
      snapshots.save(KEY, MailSnapshot.serializer(), MailSnapshot(snapshot.accounts - address))
    }
    withContext(io) { avatarFile(address).delete() }
    avatarsChanged.update { it + 1 }
  }

  /**
   * Reads every linked inbox and persists it. An account that fails keeps its last messages; one
   * Google wants allowed again is marked for the accounts screen.
   */
  public suspend fun refresh(): Result<Unit> {
    val accounts = settings.settings.first().mailAccounts
    if (accounts.isEmpty()) return Result.success(Unit)
    val previous = snapshots.flow(KEY, MailSnapshot.serializer()).first()?.accounts.orEmpty()
    val read = mutableMapOf<String, List<MailMessage>>()
    var anyFailed = false
    for (address in accounts) {
      val fetched = catchingCancellable {
        source.fetch(address, PER_ACCOUNT, withAvatar = !avatarFile(address).exists())
      }
        .onFailure(::logFailure)
        .getOrNull()
      when (fetched) {
        is MailFetch.Read -> {
          read[address] = fetched.messages
          needsSignIn.update { it - address }
          fetched.avatar?.let { saveAvatar(address, it) }
        }
        MailFetch.NeedsSignIn -> needsSignIn.update { it + address }
        null -> anyFailed = true
      }
    }
    val merged = accounts.associateWith { read[it] ?: previous[it].orEmpty() }
    snapshots.save(KEY, MailSnapshot.serializer(), MailSnapshot(merged))
    failed.value = anyFailed && read.isEmpty()
    return if (anyFailed) Result.failure(IllegalStateException("mail")) else Result.success(Unit)
  }

  private suspend fun avatars(accounts: Set<String>): Map<String, Bitmap> =
    withContext(io) {
      accounts
        .mapNotNull { address ->
          avatarFile(address)
            .takeIf { it.exists() }
            ?.let { BitmapFactory.decodeFile(it.path) }
            ?.let { address to it }
        }
        .toMap()
    }

  private suspend fun saveAvatar(address: String, bytes: ByteArray) {
    withContext(io) { avatarFile(address).apply { parentFile?.mkdirs() }.writeBytes(bytes) }
    avatarsChanged.update { it + 1 }
  }

  /* Named by a hash, so the address itself is not in a file name. */
  private fun avatarFile(address: String): File {
    val hash =
      MessageDigest.getInstance("SHA-256").digest(address.toByteArray()).joinToString("") {
        "%02x".format(it)
      }
    return File(context.filesDir, "mail_avatars/$hash")
  }

  /* Only the error's type: a message could carry an address or a subject. */
  private fun logFailure(error: Throwable) {
    Log.w(TAG, "Gmail unreachable: ${error::class.simpleName}")
  }

  private companion object {
    const val TAG = "PiviMail"
    const val KEY = "mail"
    const val PER_ACCOUNT = 10
    const val SHOWN = 20
  }
}
