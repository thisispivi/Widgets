package dev.pivi.widgets.feature.alarms

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow

/** The stored alarm; days are a bitmask (Monday = bit 0) so the row needs no join table. */
@Entity(tableName = "alarms")
internal data class AlarmEntity(
  @PrimaryKey(autoGenerate = true) val id: Long,
  val minuteOfDay: Int,
  val days: Int,
  val label: String,
  val ringtone: String?,
  val vibrate: Boolean,
  val enabled: Boolean,
  val snoozedUntil: Long?,
) {
  fun toAlarm(): Alarm =
    Alarm(
      id = id,
      time = LocalTime.of(minuteOfDay / MINUTES_PER_HOUR, minuteOfDay % MINUTES_PER_HOUR),
      days = DayOfWeek.entries.filterTo(mutableSetOf()) { days and (1 shl it.ordinal) != 0 },
      label = label,
      ringtone = ringtone,
      vibrate = vibrate,
      enabled = enabled,
      snoozedUntil = snoozedUntil?.let(Instant::ofEpochMilli),
    )

  companion object {
    private const val MINUTES_PER_HOUR = 60

    fun from(alarm: Alarm): AlarmEntity =
      AlarmEntity(
        id = alarm.id,
        minuteOfDay = alarm.time.hour * MINUTES_PER_HOUR + alarm.time.minute,
        days = alarm.days.fold(0) { mask, day -> mask or (1 shl day.ordinal) },
        label = alarm.label,
        ringtone = alarm.ringtone,
        vibrate = alarm.vibrate,
        enabled = alarm.enabled,
        snoozedUntil = alarm.snoozedUntil?.toEpochMilli(),
      )
  }
}

/** Alarm queries. */
@Dao
internal interface AlarmDao {
  @Query("SELECT * FROM alarms ORDER BY minuteOfDay") fun observeAll(): Flow<List<AlarmEntity>>

  @Query("SELECT * FROM alarms") suspend fun all(): List<AlarmEntity>

  @Query("SELECT * FROM alarms WHERE id = :id") suspend fun get(id: Long): AlarmEntity?

  @Upsert suspend fun upsert(alarm: AlarmEntity): Long

  @Query("DELETE FROM alarms WHERE id = :id") suspend fun delete(id: Long)
}

/** The alarm database. It lives in device-protected storage so alarms reschedule before unlock. */
@Database(entities = [AlarmEntity::class], version = 1)
internal abstract class AlarmDatabase : RoomDatabase() {
  abstract fun alarms(): AlarmDao
}
