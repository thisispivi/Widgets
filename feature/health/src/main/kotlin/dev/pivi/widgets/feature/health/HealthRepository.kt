package dev.pivi.widgets.feature.health

import android.content.Context
import androidx.activity.result.contract.ActivityResultContract
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.core.common.catchingCancellable
import dev.pivi.widgets.core.datastore.SnapshotStore
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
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
 * @property activeMinutes the sum of today's exercise sessions. Samsung Health's own "active time"
 *   is not shared through Health Connect, so this can differ from the number in Samsung Health.
 * @property caloriesAreTotal no active-calorie data today, so [calories] is total energy burned.
 */
@Serializable
public data class HealthSummary(
  val date: String,
  val steps: Long,
  val activeMinutes: Long,
  val calories: Long,
  val caloriesAreTotal: Boolean,
)

/** Where Health Connect stands on this phone. */
public enum class HealthAccess {
  /** Not installed or not supported; on Android 14+ it is built in, so this means "update". */
  Unavailable,

  /** Installed, but the read permissions are missing. */
  NotGranted,

  /** Foreground reads work; the widget only refreshes while the app is open. */
  ForegroundOnly,

  /** Everything, including reads while the app is closed. */
  Full,
}

/**
 * Today's totals from Health Connect, which Samsung Health feeds through its built-in sync. Health
 * data never leaves the device and is never logged: errors are reported without their messages.
 */
@Singleton
public class HealthRepository
@Inject
internal constructor(
  @param:ApplicationContext private val context: Context,
  private val snapshots: SnapshotStore,
  private val clock: Clock,
) {
  private val checks = MutableStateFlow(0)
  private val failed = MutableStateFlow(false)

  /** The permissions onboarding requests, background read included when the phone supports it. */
  public val permissions: Set<String> =
    setOf(
      HealthPermission.getReadPermission(StepsRecord::class),
      HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
      HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
      HealthPermission.getReadPermission(ExerciseSessionRecord::class),
    )

  /** The Health Connect permission screen. */
  public fun permissionContract(): ActivityResultContract<Set<String>, Set<String>> =
    PermissionController.createRequestPermissionResultContract()

  /** The permissions to request now: the read set, plus background read if supported. */
  public suspend fun requestedPermissions(): Set<String> =
    if (backgroundSupported())
      permissions + HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND
    else permissions

  /** What the widget's health section renders. */
  public val state: Flow<SectionState<HealthSummary>> =
    combine(snapshots.flow(KEY, HealthSummary.serializer()), checks, failed) { summary, _, failed ->
      when {
        access() < HealthAccess.ForegroundOnly -> SectionState.NeedsSetup(Section.Health)
        summary != null && summary.date == LocalDate.now(clock).toString() ->
          SectionState.Ready(summary)
        failed -> SectionState.Error(context.getString(R.string.health_error))
        else -> SectionState.Loading
      }
    }

  /** Where Health Connect stands; onboarding and the scheduler read it. */
  public suspend fun access(): HealthAccess {
    if (HealthConnectClient.getSdkStatus(context) != HealthConnectClient.SDK_AVAILABLE) {
      return HealthAccess.Unavailable
    }
    val granted = client().permissionController.getGrantedPermissions()
    return when {
      !granted.containsAll(permissions) -> HealthAccess.NotGranted
      HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND in granted -> HealthAccess.Full
      else -> HealthAccess.ForegroundOnly
    }
  }

  /** Re-reads [access] for the widget after the owner changed a permission. */
  public fun recheck() {
    checks.update { it + 1 }
  }

  /** Reads today's totals and persists them; a failure keeps the last snapshot. */
  public suspend fun refresh(): Result<Unit> {
    if (access() < HealthAccess.ForegroundOnly) return Result.success(Unit)
    val start = LocalDate.now(clock).atStartOfDay(clock.zone).toInstant()
    return catchingCancellable {
      val result =
        client()
          .aggregate(
            AggregateRequest(
              metrics =
                setOf(
                  StepsRecord.COUNT_TOTAL,
                  ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL,
                  TotalCaloriesBurnedRecord.ENERGY_TOTAL,
                  ExerciseSessionRecord.EXERCISE_DURATION_TOTAL,
                ),
              timeRangeFilter = TimeRangeFilter.between(start, clock.instant()),
            )
          )
      val summary =
        summarize(
          date = LocalDate.now(clock),
          steps = result[StepsRecord.COUNT_TOTAL],
          activeKcal = result[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories,
          totalKcal = result[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories,
          exercise = result[ExerciseSessionRecord.EXERCISE_DURATION_TOTAL],
        )
      snapshots.save(KEY, HealthSummary.serializer(), summary)
    }
      .onSuccess { failed.value = false }
      .onFailure { failed.value = true }
  }

  private suspend fun backgroundSupported(): Boolean =
    HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE &&
      client()
        .features
        .getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND) ==
        HealthConnectFeatures.FEATURE_STATUS_AVAILABLE

  private fun client(): HealthConnectClient = HealthConnectClient.getOrCreate(context)

  private companion object {
    const val KEY = "health"
  }
}

/**
 * Builds the summary from Health Connect's aggregates. Active calories are preferred; with none
 * recorded today, total calories stand in and are labelled as such.
 */
internal fun summarize(
  date: LocalDate,
  steps: Long?,
  activeKcal: Double?,
  totalKcal: Double?,
  exercise: Duration?,
): HealthSummary {
  val useTotal = (activeKcal == null || activeKcal <= 0.0) && totalKcal != null
  return HealthSummary(
    date = date.toString(),
    steps = steps ?: 0,
    activeMinutes = exercise?.toMinutes() ?: 0,
    calories = (if (useTotal) totalKcal else activeKcal)?.toLong() ?: 0,
    caloriesAreTotal = useTotal,
  )
}
