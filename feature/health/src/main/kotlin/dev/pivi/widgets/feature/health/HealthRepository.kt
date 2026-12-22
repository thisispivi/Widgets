package dev.pivi.widgets.feature.health

import android.app.Activity
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.core.common.catchingCancellable
import dev.pivi.widgets.core.datastore.SettingsRepository
import dev.pivi.widgets.core.datastore.SnapshotStore
import dev.pivi.widgets.core.model.HealthProvider
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable

/**
 * Today's activity totals.
 *
 * @property activeMinutes the source's active time: Samsung Health's own number, or the sum of
 *   today's exercise sessions in Health Connect.
 * @property calories active calories, as Samsung Health's own widget shows them.
 * @property healthConnect read from Health Connect, so a tap opens Google Fit or Health Connect
 *   instead of Samsung Health. Defaulted, so a snapshot saved before the field existed decodes.
 */
@Serializable
public data class HealthSummary(
  val date: String,
  val steps: Long,
  val activeMinutes: Long,
  val calories: Long,
  val healthConnect: Boolean = false,
)

/**
 * Today's totals from Samsung Health or Health Connect, as settings choose (by default Samsung
 * Health when the phone has it). Health data never leaves the device and is never logged: errors
 * are reported without their messages.
 */
@Singleton
public class HealthRepository
internal constructor(
  private val context: Context,
  private val settings: SettingsRepository,
  private val snapshots: SnapshotStore,
  private val clock: Clock,
  private val samsung: HealthSource,
  private val healthConnect: HealthSource,
) {
  /* Hilt injects the real sources; tests call the primary constructor with fakes. */
  @Inject
  internal constructor(
    @ApplicationContext context: Context,
    samsung: SamsungHealthSource,
    healthConnect: HealthConnectSource,
    settings: SettingsRepository,
    snapshots: SnapshotStore,
    clock: Clock,
  ) : this(context, settings, snapshots, clock, samsung, healthConnect)

  private val checks = MutableStateFlow(0)
  private val failed = MutableStateFlow(false)

  /** What the widget's health section renders. */
  public val state: Flow<SectionState<HealthSummary>> =
    combine(
      snapshots.flow(KEY, HealthSummary.serializer()),
      settings.settings,
      checks,
      failed,
    ) { summary, _, _, failed ->
      val access = catchingCancellable { access() }.getOrNull()
      when {
        access != null && access != HealthAccess.Granted -> SectionState.NeedsSetup(Section.Health)
        summary != null && summary.date == LocalDate.now(clock).toString() ->
          SectionState.Ready(summary)
        failed || access == null -> SectionState.Error(context.getString(R.string.health_error))
        else -> SectionState.Loading
      }
    }

  /**
   * The source in use: the one settings name, or for [HealthProvider.Auto] Samsung Health when it
   * is installed and set up enough to ask for access, Health Connect otherwise. Never `Auto`.
   */
  public suspend fun provider(): HealthProvider =
    when (settings.settings.first().healthProvider) {
      HealthProvider.SamsungHealth -> HealthProvider.SamsungHealth
      HealthProvider.HealthConnect -> HealthProvider.HealthConnect
      HealthProvider.Auto ->
        when (samsung.access()) {
          HealthAccess.SdkMissing,
          HealthAccess.Unavailable -> HealthProvider.HealthConnect
          HealthAccess.NotGranted,
          HealthAccess.Granted -> HealthProvider.SamsungHealth
        }
    }

  /** Where the source in use stands; the accounts screen and the scheduler read it. */
  public suspend fun access(): HealthAccess = source().access()

  /** Asks the owner for access from [activity], then re-reads it for the widget. */
  public suspend fun requestAccess(activity: Activity) {
    source().requestAccess(activity)
    recheck()
  }

  /** Gives back the access of the source in use, then re-reads it for the widget. */
  public suspend fun disconnect(activity: Activity) {
    source().disconnect(activity)
    recheck()
  }

  /** Re-reads [access] for the widget after the owner changed a permission. */
  public fun recheck() {
    checks.update { it + 1 }
  }

  /**
   * Reads today's totals and persists them; the result says whether they changed. A failure keeps
   * the last snapshot.
   */
  public suspend fun refresh(): Result<Boolean> = catchingCancellable {
    val provider = provider()
    if (source(provider).access() == HealthAccess.Granted) save(provider) else false
  }
    .onSuccess { failed.value = false }
    .onFailure { failed.value = true }

  private suspend fun save(provider: HealthProvider): Boolean {
    val now = LocalDateTime.now(clock)
    val totals = source(provider).totals(now.toLocalDate().atStartOfDay(), now)
    val summary =
      summarize(now.toLocalDate(), totals)
        .copy(healthConnect = provider == HealthProvider.HealthConnect)
    return snapshots.save(KEY, HealthSummary.serializer(), summary)
  }

  private suspend fun source(): HealthSource = source(provider())

  private fun source(provider: HealthProvider): HealthSource =
    if (provider == HealthProvider.HealthConnect) healthConnect else samsung

  private companion object {
    const val KEY = "health"
  }
}

/** Builds the summary from the source's totals; a metric with no data today is zero. */
internal fun summarize(date: LocalDate, totals: HealthTotals): HealthSummary =
  HealthSummary(
    date = date.toString(),
    steps = totals.steps ?: 0,
    activeMinutes = totals.activeTime?.toMinutes() ?: 0,
    calories = totals.activeKcal?.toLong() ?: 0,
  )
