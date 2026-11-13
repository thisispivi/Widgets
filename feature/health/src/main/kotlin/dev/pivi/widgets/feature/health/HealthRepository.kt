package dev.pivi.widgets.feature.health

import android.app.Activity
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.core.common.catchingCancellable
import dev.pivi.widgets.core.datastore.SnapshotStore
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
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable

/**
 * Today's activity totals.
 *
 * @property activeMinutes Samsung Health's active time, the same number its app shows.
 * @property calories active calories, as Samsung Health's own widget shows them.
 */
@Serializable
public data class HealthSummary(
  val date: String,
  val steps: Long,
  val activeMinutes: Long,
  val calories: Long,
)

/**
 * Today's totals from Samsung Health. Health data never leaves the device and is never logged:
 * errors are reported without their messages.
 */
@Singleton
public class HealthRepository
@Inject
internal constructor(
  @param:ApplicationContext private val context: Context,
  private val source: HealthSource,
  private val snapshots: SnapshotStore,
  private val clock: Clock,
) {
  private val checks = MutableStateFlow(0)
  private val failed = MutableStateFlow(false)

  /** What the widget's health section renders. */
  public val state: Flow<SectionState<HealthSummary>> =
    combine(snapshots.flow(KEY, HealthSummary.serializer()), checks, failed) { summary, _, failed ->
      when {
        access() != HealthAccess.Granted -> SectionState.NeedsSetup(Section.Health)
        summary != null && summary.date == LocalDate.now(clock).toString() ->
          SectionState.Ready(summary)
        failed -> SectionState.Error(context.getString(R.string.health_error))
        else -> SectionState.Loading
      }
    }

  /** Where Samsung Health stands; onboarding and the scheduler read it. */
  public suspend fun access(): HealthAccess = source.access()

  /** Asks the owner for access from [activity], then re-reads it for the widget. */
  public suspend fun requestAccess(activity: Activity) {
    source.requestAccess(activity)
    recheck()
  }

  /** Re-reads [access] for the widget after the owner changed a permission. */
  public fun recheck() {
    checks.update { it + 1 }
  }

  /** Reads today's totals and persists them; a failure keeps the last snapshot. */
  public suspend fun refresh(): Result<Unit> {
    if (access() != HealthAccess.Granted) return Result.success(Unit)
    val now = LocalDateTime.now(clock)
    return catchingCancellable {
      val totals = source.totals(now.toLocalDate().atStartOfDay(), now)
      snapshots.save(KEY, HealthSummary.serializer(), summarize(now.toLocalDate(), totals))
    }
      .onSuccess { failed.value = false }
      .onFailure { failed.value = true }
  }

  private companion object {
    const val KEY = "health"
  }
}

/** Builds the summary from Samsung Health's totals; a metric with no data today is zero. */
internal fun summarize(date: LocalDate, totals: HealthTotals): HealthSummary =
  HealthSummary(
    date = date.toString(),
    steps = totals.steps ?: 0,
    activeMinutes = totals.activeTime?.toMinutes() ?: 0,
    calories = totals.activeKcal?.toLong() ?: 0,
  )
