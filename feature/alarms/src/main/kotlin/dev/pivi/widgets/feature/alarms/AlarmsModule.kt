package dev.pivi.widgets.feature.alarms

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** The alarm database. */
@Module
@InstallIn(SingletonComponent::class)
internal object AlarmsModule {
  /* Device-protected storage: after a reboot alarms must be rescheduled before the first unlock. */
  @Provides
  @Singleton
  fun database(@ApplicationContext context: Context): AlarmDatabase =
    Room.databaseBuilder(
        context.createDeviceProtectedStorageContext(),
        AlarmDatabase::class.java,
        "alarms.db",
      )
      .build()

  @Provides fun dao(database: AlarmDatabase): AlarmDao = database.alarms()
}
