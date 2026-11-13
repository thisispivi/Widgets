package dev.pivi.widgets.feature.health

import android.app.Activity
import java.time.Duration
import java.time.LocalDateTime

/** How far Samsung Health is set up for this app. */
public enum class HealthAccess {
  /** This build was made without the Samsung Health Data SDK (docs/GUIDE.md, Health). */
  SdkMissing,

  /** Samsung Health is missing, outdated or not set up; asking for access offers the fix. */
  Unavailable,

  /** Samsung Health is there, but this app may not read steps and activity yet. */
  NotGranted,

  /** Today's totals can be read, also from the background jobs. */
  Granted,
}

/**
 * Today's totals as Samsung Health reports them; `null` where it has nothing for the day.
 *
 * @property activeTime Samsung Health's own active time, the number its app shows.
 */
internal data class HealthTotals(
  val steps: Long?,
  val activeTime: Duration?,
  val activeKcal: Float?,
  val totalKcal: Float?,
)

/**
 * Samsung Health as this app reads it. An interface on purpose: one implementation per build (with
 * and without the SDK, which is a manual download) and a fake for the tests.
 */
internal interface HealthSource {
  /** Where access stands. */
  suspend fun access(): HealthAccess

  /** Shows Samsung Health's permission screen, or its install/update prompt when that is needed. */
  suspend fun requestAccess(activity: Activity)

  /** The totals between [from] and [to], in the phone's local time as Samsung Health stores it. */
  suspend fun totals(from: LocalDateTime, to: LocalDateTime): HealthTotals
}
