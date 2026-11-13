package dev.pivi.widgets.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** One DataStore file per store; DataStore allows only one instance per file in a process. */
@Module
@InstallIn(SingletonComponent::class)
public object DataStoreModule {
  /** The settings store. */
  @Provides
  @Singleton
  public fun settingsRepository(@ApplicationContext context: Context): SettingsRepository =
    SettingsRepository(
      PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }
    )

  /** The snapshot store. */
  @Provides
  @Singleton
  public fun snapshotStore(@ApplicationContext context: Context): SnapshotStore =
    SnapshotStore(
      PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("snapshots") }
    )
}
