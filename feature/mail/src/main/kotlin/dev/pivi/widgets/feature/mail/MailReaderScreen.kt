package dev.pivi.widgets.feature.mail

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pivi.widgets.core.designsystem.GlassCard
import dev.pivi.widgets.core.designsystem.PiviTheme
import dev.pivi.widgets.core.designsystem.PiviTopBar
import java.time.Clock
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * The message being read and the picture of the account it came to.
 *
 * @property missing the message is no longer stored: it left the inbox, or its account was
 *   unlinked.
 */
internal data class ReaderUiState(
  val message: MailMessage? = null,
  val avatar: Bitmap? = null,
  val received: String = "",
  val missing: Boolean = false,
)

/** Reads the stored message the widget's deep link names, with its received time formatted. */
@HiltViewModel
internal class MailReaderViewModel
@Inject
constructor(savedState: SavedStateHandle, repository: MailRepository, clock: Clock) : ViewModel() {
  private val id: String = savedState["id"] ?: ""

  val state: StateFlow<ReaderUiState> =
    repository
      .message(id)
      .map { message ->
        if (message == null) {
          ReaderUiState(missing = true)
        } else {
          ReaderUiState(
            message = message,
            avatar = repository.avatar(message.account),
            received =
              message
                .received()
                .atZone(clock.zone)
                .format(
                  DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                ),
          )
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ReaderUiState())

  private companion object {
    const val STOP_TIMEOUT_MS = 5_000L
  }
}

/** The reader the mail widget opens; the nav graph passes the message id as `id`. */
@Composable
public fun MailReaderRoute(onBack: () -> Unit) {
  val viewModel: MailReaderViewModel = hiltViewModel()
  val state by viewModel.state.collectAsStateWithLifecycle()
  val context = LocalContext.current
  MailReaderScreen(
    state = state,
    onBack = onBack,
    onOpenGmail = { context.startActivity(gmailIntent(context)) },
  )
}

/** One message whole: who sent it, to which account, when, and its full text. */
@Composable
internal fun MailReaderScreen(
  state: ReaderUiState,
  onBack: () -> Unit,
  onOpenGmail: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = { PiviTopBar(stringResource(R.string.mail_reader_title), onBack = onBack) },
  ) { padding ->
    Column(
      modifier =
        Modifier.padding(padding)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      val message = state.message
      if (message == null) {
        if (state.missing) Text(stringResource(R.string.mail_reader_missing))
        return@Column
      }
      Text(message.subject, style = MaterialTheme.typography.headlineSmall)
      GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          AccountAvatar(message.account, state.avatar)
          Column(Modifier.padding(start = 12.dp)) {
            Text(message.sender, style = MaterialTheme.typography.titleMedium)
            Text(
              stringResource(R.string.mail_reader_from_to, message.senderAddress, message.account),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              state.received,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
      GlassCard(modifier = Modifier.fillMaxWidth()) {
        SelectionContainer {
          Text(message.body, style = MaterialTheme.typography.bodyLarge)
        }
      }
      FilledTonalButton(onClick = onOpenGmail, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.mail_open_gmail))
      }
    }
  }
}

/* The receiving account's picture, or its initial; the address beside it says the same in text. */
@Composable
private fun AccountAvatar(account: String, picture: Bitmap?) {
  val modifier = Modifier.size(44.dp).clip(CircleShape)
  if (picture != null) {
    Image(picture.asImageBitmap(), contentDescription = null, modifier = modifier)
  } else {
    Box(
      modifier.background(MaterialTheme.colorScheme.primaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        account.take(1).uppercase(),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
      )
    }
  }
}

/** A message from a sender with a name, to an account without a picture. */
@Preview
@Composable
private fun MailReaderScreenPreview() {
  PiviTheme {
    MailReaderScreen(
      state =
        ReaderUiState(
          message =
            MailMessage(
              id = "1",
              threadId = "1",
              account = "me@gmail.com",
              sender = "Ada",
              senderAddress = "ada@example.com",
              subject = "Lunch on Friday?",
              snippet = "Are you free",
              body = "Are you free on Friday at one?\n\nAda",
              receivedAt = 0,
              unread = true,
            ),
          received = "13 Nov 2026, 09:50",
        ),
      onBack = {},
      onOpenGmail = {},
    )
  }
}
