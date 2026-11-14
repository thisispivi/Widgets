package dev.pivi.widgets.feature.health

import android.app.Activity
import java.time.Duration
import java.time.LocalDateTime

/** How far the health source is set up for this app. */
public enum class HealthAccess {
  /** This build was made without the Samsung Health Data SDK (docs/GUIDE.md, Health). */
  SdkMissing,

  /** The source app is missing, outdated or not set up; asking for access offers the fix. */
  Unavailable,

  /** The source is there, but this app may not read steps and activity yet. */
  NotGranted,

  /** Today's totals can be read, also from the background jobs. */
  Granted,
}

/**
 * Today's totals as the source reports them; `null` where it has nothing for the day.
 *
 * @property activeTime the source's active time: Samsung Health's own number, or exercise sessions.
 */
internal data class HealthTotals(
  val steps: Long?,
  val activeTime: Duration?,
  val activeKcal: Float?,
)

/**
 * A health data source. An interface on purpose: Samsung Health (one implementation per build, with
 * and without its SDK, a manual download), Health Connect, and the fakes in the tests.
 */
internal interface HealthSource {
  /** Where access stands. */
  suspend fun access(): HealthAccess

  /** Shows the source's permission screen, or its install/update prompt when that is needed. */
  suspend fun requestAccess(activity: Activity)

  /**
   * Gives back this app's access: revoked where the source allows it, otherwise its app opens on
   * the screen where the owner revokes it.
   */
  suspend fun disconnect(activity: Activity)

  /** The totals between [from] and [to], in the phone's local time. */
  suspend fun totals(from: LocalDateTime, to: LocalDateTime): HealthTotals
}
