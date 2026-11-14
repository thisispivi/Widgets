package dev.pivi.widgets.feature.health

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.core.net.toUri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.CompletableDeferred

/**
 * Health Connect: the fallback on phones without Samsung Health, and the choice for anyone who
 * prefers it. Google Fit, Samsung Health and most fitness apps write into it. Active time is the
 * sum of today's exercise sessions there, which can differ from Samsung Health's own active time.
 */
internal class HealthConnectSource
@Inject
constructor(@param:ApplicationContext private val context: Context) : HealthSource {
  private val reads =
    setOf(
      HealthPermission.getReadPermission(StepsRecord::class),
      HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
      HealthPermission.getReadPermission(ExerciseSessionRecord::class),
    )

  override suspend fun access(): HealthAccess =
    when {
      !available() -> HealthAccess.Unavailable
      client().permissionController.getGrantedPermissions().containsAll(reads) ->
        HealthAccess.Granted
      else -> HealthAccess.NotGranted
    }

  /*
   * The permission screen is an activity result. Onboarding asks from a click, long after the
   * activity started, so the launcher is registered on the registry directly: the lifecycle-bound
   * helper only works before onStart.
   */
  override suspend fun requestAccess(activity: Activity) {
    if (!available()) {
      activity.startActivity(Intent(Intent.ACTION_VIEW, INSTALL.toUri()))
      return
    }
    val registry = (activity as? ComponentActivity)?.activityResultRegistry ?: return
    val answered = CompletableDeferred<Unit>()
    val launcher =
      registry.register(REQUEST_KEY, PermissionController.createRequestPermissionResultContract()) {
        answered.complete(Unit)
      }
    try {
      launcher.launch(requested())
      answered.await()
    } finally {
      launcher.unregister()
    }
  }

  override suspend fun disconnect(activity: Activity) {
    if (available()) client().permissionController.revokeAllPermissions()
  }

  override suspend fun totals(from: LocalDateTime, to: LocalDateTime): HealthTotals {
    val result =
      client()
        .aggregate(
          AggregateRequest(
            metrics =
              setOf(
                StepsRecord.COUNT_TOTAL,
                ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL,
                ExerciseSessionRecord.EXERCISE_DURATION_TOTAL,
              ),
            timeRangeFilter = TimeRangeFilter.between(from, to),
          )
        )
    return HealthTotals(
      steps = result[StepsRecord.COUNT_TOTAL],
      activeTime = result[ExerciseSessionRecord.EXERCISE_DURATION_TOTAL],
      activeKcal =
        result[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories?.toFloat(),
    )
  }

  /* The workers read while the app is closed, which needs its own permission where it exists. */
  private suspend fun requested(): Set<String> {
    val background =
      client()
        .features
        .getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND) ==
        HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
    return if (background) reads + HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND
    else reads
  }

  private fun available(): Boolean =
    HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

  private fun client(): HealthConnectClient = HealthConnectClient.getOrCreate(context)

  private companion object {
    const val REQUEST_KEY = "health-connect-permissions"

    /* Health Connect's store page, which also offers the update when it is outdated. */
    const val INSTALL = "market://details?id=com.google.android.apps.healthdata"
  }
}
