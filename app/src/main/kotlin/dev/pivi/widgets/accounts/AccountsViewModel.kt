package dev.pivi.widgets.accounts

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.R
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.model.HealthProvider
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.feature.calendar.CalendarRepository
import dev.pivi.widgets.feature.health.HealthAccess
import dev.pivi.widgets.feature.health.HealthRepository
import dev.pivi.widgets.feature.mail.MailRepository
import dev.pivi.widgets.feature.smarthome.BridgeAccess
import dev.pivi.widgets.feature.smarthome.LightRepository
import dev.pivi.widgets.refresh.RefreshScheduler
import dev.pivi.widgets.widgets.WidgetRefresher
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Each account and permission the widgets read, with what links or unlinks it. The status is
 * re-read when the owner returns from a system screen.
 *
 * @property health the health repository, which the route asks for access from its activity.
 * @property light the light repository, whose bridge access decides the light row's button.
 */
@HiltViewModel
internal class AccountsViewModel
@Inject
constructor(
  @param:ApplicationContext private val context: Context,
  private val settings: SettingsRepository,
  private val calendar: CalendarRepository,
  internal val health: HealthRepository,
  internal val light: LightRepository,
  private val mail: MailRepository,
  private val scheduler: RefreshScheduler,
  private val refresher: WidgetRefresher,
) : ViewModel() {
  private val checks = MutableStateFlow(0)

  /* While pairing, the light row says what to do on the bridge. */
  private val pairing = MutableStateFlow(false)

  /* Google refused the last link, usually because the app is not registered with it. */
  private val linkFailed = MutableStateFlow(false)

  val rows: StateFlow<List<SetupRow>> =
    combine(settings.settings, checks, pairing, mail.accountsNeedingSignIn, linkFailed) {
        settings,
        _,
        pairing,
        signIn,
        failed ->
        listOf(
          settings.location?.let {
            SetupRow(
              Section.Weather,
              SetupStatus.Ready,
              it.name,
              string(R.string.setup_change),
              string(R.string.accounts_clear),
            )
          }
            ?: SetupRow(
              Section.Weather,
              SetupStatus.NotSetUp,
              string(R.string.setup_weather_missing),
              string(R.string.setup_choose),
            ),
          if (calendar.hasPermission()) {
            SetupRow(
              Section.Calendar,
              SetupStatus.Ready,
              string(R.string.setup_calendar_ready),
              null,
              string(R.string.accounts_manage),
            )
          } else {
            SetupRow(
              Section.Calendar,
              SetupStatus.Missing,
              string(R.string.setup_calendar_missing),
              string(R.string.setup_allow),
            )
          },
          healthRow(health.provider(), health.access()),
          lightRow(light.access(), settings.light?.name, pairing),
          mailRow(settings.mailAccounts, signIn, failed),
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

  private fun healthRow(provider: HealthProvider, access: HealthAccess): SetupRow {
    val name =
      string(
        if (provider == HealthProvider.HealthConnect) R.string.provider_health_connect
        else R.string.provider_samsung_health
      )
    val unavailable =
      if (provider == HealthProvider.HealthConnect) {
        Triple(
          SetupStatus.NotSetUp,
          string(R.string.setup_health_connect_unavailable),
          R.string.setup_install,
        )
      } else {
        Triple(SetupStatus.NotSetUp, string(R.string.setup_health_unavailable), R.string.setup_fix)
      }
    val (status, detail, fix) =
      when (access) {
        HealthAccess.SdkMissing ->
          Triple(SetupStatus.NotSetUp, string(R.string.setup_health_sdk_missing), null)
        HealthAccess.Unavailable -> unavailable
        HealthAccess.NotGranted ->
          Triple(
            SetupStatus.Missing,
            context.getString(R.string.setup_health_missing, name),
            R.string.setup_allow,
          )
        HealthAccess.Granted ->
          Triple(SetupStatus.Ready, context.getString(R.string.setup_health_ready, name), null)
      }
    val disconnect = string(R.string.accounts_disconnect).takeIf { access == HealthAccess.Granted }
    return SetupRow(Section.Health, status, detail, fix?.let(::string), disconnect)
  }

  private fun lightRow(access: BridgeAccess, chosen: String?, pairing: Boolean): SetupRow {
    val (status, detail, fix) =
      when {
        pairing -> Triple(SetupStatus.Missing, string(R.string.setup_light_pairing), null)
        access == BridgeAccess.NoLocalNetwork ->
          Triple(
            SetupStatus.Missing,
            string(R.string.setup_light_local_network),
            R.string.setup_allow,
          )
        access == BridgeAccess.NotPaired ->
          Triple(
            SetupStatus.Missing,
            string(R.string.setup_light_not_paired),
            R.string.setup_connect,
          )
        chosen == null ->
          Triple(SetupStatus.NotSetUp, string(R.string.setup_light_choose), R.string.setup_choose)
        else -> Triple(SetupStatus.Ready, chosen, R.string.setup_change)
      }
    val forget =
      string(R.string.accounts_forget).takeIf { access == BridgeAccess.Paired && !pairing }
    return SetupRow(Section.Light, status, detail, fix?.let(::string), forget)
  }

  private fun mailRow(accounts: Set<String>, signIn: Set<String>, failed: Boolean): SetupRow {
    val again = signIn intersect accounts
    val (status, detail) =
      when {
        accounts.isEmpty() && failed -> SetupStatus.Missing to string(R.string.setup_mail_failed)
        accounts.isEmpty() -> SetupStatus.NotSetUp to string(R.string.setup_mail_missing)
        again.isNotEmpty() ->
          SetupStatus.Missing to
            context.getString(R.string.setup_mail_sign_in, again.joinToString(", "))
        else -> SetupStatus.Ready to string(R.string.setup_mail_ready)
      }
    val fix =
      if (accounts.isEmpty()) R.string.accounts_link_account else R.string.accounts_add_account
    return SetupRow(Section.Mail, status, detail, string(fix), linked = accounts.sorted())
  }

  /**
   * Links [address], picked in the system's account chooser, after Google's consent from
   * [activity]; picking an account that needs access again renews it.
   */
  fun linkMail(activity: Activity, address: String) {
    viewModelScope.launch {
      linkFailed.value = !mail.link(activity, address)
      permissionsChanged()
    }
  }

  /** Unlinks [address] and deletes its mail from the phone. */
  fun unlinkMail(address: String) {
    viewModelScope.launch {
      mail.unlink(address)
      permissionsChanged()
    }
  }

  /**
   * Pairs with the Hue Bridge while the owner presses its link button, then opens the light picker
   * through [onPaired].
   */
  fun pairLight(onPaired: () -> Unit) {
    if (pairing.value) return
    viewModelScope.launch {
      pairing.value = true
      val paired = light.pair()
      pairing.value = false
      permissionsChanged()
      if (paired) onPaired()
    }
  }

  /** Forgets the weather place, so the widget asks for one again. */
  fun clearWeather() {
    viewModelScope.launch {
      settings.setFollowLocation(false)
      settings.setLocation(null)
      refresher.refresh()
    }
  }

  /** Forgets the Hue Bridge and the light. */
  fun forgetLight() {
    viewModelScope.launch {
      light.forget()
      permissionsChanged()
    }
  }

  /** Gives back the health source's access from [activity]. */
  fun disconnectHealth(activity: Activity) {
    viewModelScope.launch {
      health.disconnect(activity)
      permissionsChanged()
    }
  }

  /** Re-reads permission states. */
  fun recheck() {
    checks.update { it + 1 }
  }

  /** A permission was granted or denied: re-read, start the jobs it unlocks, and redraw. */
  fun permissionsChanged() {
    recheck()
    health.recheck()
    light.recheck()
    calendar.invalidate()
    viewModelScope.launch {
      scheduler.scheduleAll()
      health.refresh()
      refresher.refresh()
    }
  }

  private fun string(id: Int): String = context.getString(id)

  private companion object {
    const val STOP_TIMEOUT_MS = 5_000L
  }
}
