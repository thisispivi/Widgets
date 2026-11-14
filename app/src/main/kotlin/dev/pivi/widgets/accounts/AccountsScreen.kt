package dev.pivi.widgets.accounts

import android.Manifest
import android.accounts.AccountManager
import android.app.Activity
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pivi.widgets.R
import dev.pivi.widgets.core.designsystem.GlassCard
import dev.pivi.widgets.core.designsystem.PiviTheme
import dev.pivi.widgets.core.designsystem.R as DesignR
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.feature.smarthome.BridgeAccess
import dev.pivi.widgets.feature.smarthome.LOCAL_NETWORK_PERMISSION
import kotlinx.coroutines.launch

/** Whether a section can show data, and if not, how bad it is. */
internal enum class SetupStatus {
  Ready,
  NotSetUp,
  Missing,
}

/**
 * One account row: a section, its status, a line of detail, the label of its fix, and the label of
 * the action that unlinks it once it is linked.
 *
 * @property linked the accounts of a section that links several (mail), each unlinked on its own.
 */
internal data class SetupRow(
  val section: Section,
  val status: SetupStatus,
  val detail: String,
  val fixLabel: String?,
  val disconnectLabel: String? = null,
  val linked: List<String> = emptyList(),
)

/**
 * What each row's buttons do; the route wires them to permission launchers and screens. The account
 * is set when one of a row's [SetupRow.linked] accounts is unlinked.
 */
internal data class SetupActions(
  val fix: (Section) -> Unit,
  val disconnect: (Section, String?) -> Unit,
)

/**
 * The accounts and permissions behind every widget, one card per section, each with the button that
 * links it and, once linked, the one that unlinks it. Widget sections that need setup deep-link
 * here with their section [highlighted].
 */
@Composable
internal fun AccountsRoute(
  highlighted: Section?,
  contentPadding: PaddingValues,
  onOpenWeatherLocation: () -> Unit,
  onOpenLightPicker: () -> Unit,
) {
  val context = LocalContext.current
  val viewModel: AccountsViewModel = hiltViewModel()
  val rows by viewModel.rows.collectAsStateWithLifecycle()
  /* Permissions change in system screens; re-check whenever the owner comes back. */
  LifecycleResumeEffect(Unit) {
    viewModel.recheck()
    onPauseOrDispose {}
  }
  val calendarPermission =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      viewModel.permissionsChanged()
    }
  val localNetwork =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      viewModel.permissionsChanged()
      if (granted) viewModel.pairLight(onOpenLightPicker)
    }
  val scope = rememberCoroutineScope()
  val activity = context as? Activity
  /* The system's own account chooser: the app sees only the account the owner picks. */
  val chooseAccount =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      val address = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
      if (address != null && activity != null) viewModel.linkMail(activity, address)
    }
  AccountsScreen(
    rows = rows,
    highlighted = highlighted,
    contentPadding = contentPadding,
    actions =
      SetupActions(
        fix = { section ->
          when (section) {
            Section.Weather -> onOpenWeatherLocation()
            Section.Calendar -> calendarPermission.launch(Manifest.permission.READ_CALENDAR)
            Section.Health ->
              scope.launch {
                activity?.let { viewModel.health.requestAccess(it) }
                viewModel.permissionsChanged()
              }
            Section.Light ->
              scope.launch {
                when (viewModel.light.access()) {
                  BridgeAccess.NoLocalNetwork -> localNetwork.launch(LOCAL_NETWORK_PERMISSION)
                  BridgeAccess.NotPaired -> viewModel.pairLight(onOpenLightPicker)
                  BridgeAccess.Paired -> onOpenLightPicker()
                }
              }
            Section.Mail ->
              chooseAccount.launch(
                AccountManager.newChooseAccountIntent(
                  null,
                  null,
                  arrayOf(GOOGLE_ACCOUNT),
                  null,
                  null,
                  null,
                  null,
                )
              )
          }
        },
        disconnect = { section, account -> disconnect(section, account, viewModel, activity) },
      ),
  )
}

/* Unlinking: each source has its own way, from forgetting a setting to the system's own page. */
private fun disconnect(
  section: Section,
  account: String?,
  viewModel: AccountsViewModel,
  activity: Activity?,
) {
  when (section) {
    Section.Weather -> viewModel.clearWeather()
    /* A granted runtime permission can only be revoked from the app's system page. */
    Section.Calendar ->
      activity?.startActivity(
        Intent(
          Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
          "package:${activity.packageName}".toUri(),
        )
      )
    Section.Health -> activity?.let(viewModel::disconnectHealth)
    Section.Light -> viewModel.forgetLight()
    Section.Mail -> account?.let(viewModel::unlinkMail)
  }
}

/** The account cards for [rows]. */
@Composable
internal fun AccountsScreen(
  rows: List<SetupRow>,
  highlighted: Section?,
  contentPadding: PaddingValues,
  actions: SetupActions,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Text(
        stringResource(R.string.accounts_intro),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    items(rows, key = { it.section }) { row ->
      AccountCard(row, row.section == highlighted, actions)
    }
  }
}

@Composable
private fun AccountCard(row: SetupRow, highlighted: Boolean, actions: SetupActions) {
  val colors = MaterialTheme.colorScheme
  GlassCard(modifier = Modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      /* The highlighted row, the one a widget tap asked for, gets the filled disc. */
      Box(
        modifier =
          Modifier.size(44.dp)
            .background(if (highlighted) colors.primary else colors.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          painterResource(row.section.icon()),
          contentDescription = null,
          tint = if (highlighted) colors.onPrimary else colors.onPrimaryContainer,
          modifier = Modifier.size(24.dp),
        )
      }
      Spacer(Modifier.width(16.dp))
      Column(Modifier.weight(1f)) {
        Text(stringResource(row.section.title()), style = MaterialTheme.typography.titleMedium)
        Text(
          text = stringResource(row.status.label()) + " · " + row.detail,
          style = MaterialTheme.typography.bodyMedium,
          color = if (row.status == SetupStatus.Ready) colors.onSurfaceVariant else colors.error,
        )
      }
    }
    row.linked.forEach { account ->
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(account, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = { actions.disconnect(row.section, account) }) {
          Text(stringResource(R.string.accounts_unlink))
        }
      }
    }
    if (row.fixLabel != null || row.disconnectLabel != null) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
      ) {
        if (row.disconnectLabel != null) {
          OutlinedButton(onClick = { actions.disconnect(row.section, null) }) {
            Text(row.disconnectLabel)
          }
        }
        if (row.fixLabel != null) {
          FilledTonalButton(onClick = { actions.fix(row.section) }) { Text(row.fixLabel) }
        }
      }
    }
  }
}

/* The status as a word too, so it is never conveyed by the detail's color alone. */
private fun SetupStatus.label(): Int =
  when (this) {
    SetupStatus.Ready -> R.string.accounts_status_ready
    SetupStatus.NotSetUp -> R.string.accounts_status_not_set_up
    SetupStatus.Missing -> R.string.accounts_status_missing
  }

private fun Section.title(): Int =
  when (this) {
    Section.Weather -> R.string.section_weather
    Section.Calendar -> R.string.section_calendar
    Section.Health -> R.string.section_health
    Section.Light -> R.string.section_light
    Section.Mail -> R.string.section_mail
  }

private fun Section.icon(): Int =
  when (this) {
    Section.Weather -> DesignR.drawable.ic_location_on
    Section.Calendar -> DesignR.drawable.ic_event
    Section.Health -> DesignR.drawable.ic_h_directions_walk
    Section.Light -> DesignR.drawable.ic_bulb_on
    Section.Mail -> DesignR.drawable.ic_mail
  }

private const val GOOGLE_ACCOUNT = "com.google"

/** One card in each status. */
@Preview
@Composable
private fun AccountsScreenPreview() {
  PiviTheme {
    AccountsScreen(
      rows =
        listOf(
          SetupRow(Section.Weather, SetupStatus.Ready, "Cagliari", "Change", "Clear"),
          SetupRow(Section.Calendar, SetupStatus.Missing, "Calendar access is off", "Allow"),
          SetupRow(Section.Health, SetupStatus.NotSetUp, "Install Health Connect", "Install"),
        ),
      highlighted = Section.Calendar,
      contentPadding = PaddingValues(16.dp),
      actions = SetupActions({}, { _, _ -> }),
    )
  }
}
