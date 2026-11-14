package dev.pivi.widgets.feature.health

import android.app.Activity
import android.content.Context
import com.samsung.android.sdk.health.data.HealthDataService
import com.samsung.android.sdk.health.data.HealthDataStore
import com.samsung.android.sdk.health.data.data.AggregateOperation
import com.samsung.android.sdk.health.data.error.HealthDataException
import com.samsung.android.sdk.health.data.error.ResolvablePlatformException
import com.samsung.android.sdk.health.data.permission.AccessType
import com.samsung.android.sdk.health.data.permission.Permission
import com.samsung.android.sdk.health.data.request.AggregateRequest
import com.samsung.android.sdk.health.data.request.DataType
import com.samsung.android.sdk.health.data.request.DataTypes
import com.samsung.android.sdk.health.data.request.LocalTimeFilter
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDateTime
import javax.inject.Inject

/**
 * Samsung Health through its Data SDK. Without Samsung's partner approval it reads only while
 * Samsung Health's developer mode for the Data SDK is on (docs/GUIDE.md, Health).
 */
internal class SamsungHealthSource
@Inject
constructor(@param:ApplicationContext private val context: Context) : HealthSource {
  private val store: HealthDataStore by lazy { HealthDataService.getStore(context) }

  private val permissions =
    setOf(
      Permission.of(DataTypes.STEPS, AccessType.READ),
      Permission.of(DataTypes.ACTIVITY_SUMMARY, AccessType.READ),
    )

  /* Any SDK error here means Samsung Health cannot answer yet: missing, outdated or not set up. */
  override suspend fun access(): HealthAccess =
    try {
      if (store.getGrantedPermissions(permissions).containsAll(permissions)) HealthAccess.Granted
      else HealthAccess.NotGranted
    } catch (_: HealthDataException) {
      HealthAccess.Unavailable
    }

  override suspend fun requestAccess(activity: Activity) {
    try {
      store.requestPermissions(permissions, activity)
    } catch (e: ResolvablePlatformException) {
      /* Samsung Health to install, update or open once: its own screen walks the owner through. */
      if (e.hasResolution) e.resolve(activity)
    }
  }

  /* The Data SDK cannot revoke its own access; Samsung Health's app is where the owner does. */
  override suspend fun disconnect(activity: Activity) {
    context.packageManager.getLaunchIntentForPackage(SAMSUNG_HEALTH)?.let(activity::startActivity)
  }

  override suspend fun totals(from: LocalDateTime, to: LocalDateTime): HealthTotals {
    val filter = LocalTimeFilter.of(from, to)
    return HealthTotals(
      steps = total(DataType.StepsType.TOTAL, filter),
      activeTime = total(DataType.ActivitySummaryType.TOTAL_ACTIVE_TIME, filter),
      activeKcal = total(DataType.ActivitySummaryType.TOTAL_ACTIVE_CALORIES_BURNED, filter),
    )
  }

  private companion object {
    const val SAMSUNG_HEALTH = "com.sec.android.app.shealth"
  }

  private suspend fun <T : Any> total(
    operation: AggregateOperation<T, AggregateRequest.LocalTimeBuilder<T>>,
    filter: LocalTimeFilter,
  ): T? =
    store
      .aggregateData(operation.requestBuilder.setLocalTimeFilter(filter).build())
      .dataList
      .firstNotNullOfOrNull { it.value }
}
