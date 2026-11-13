package dev.pivi.widgets.core.testing

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * An in-memory Preferences DataStore. The real one writes a temp file and renames it over the old
 * one, which Windows refuses while the file is open, so file-backed stores make JVM tests fail
 * locally while passing on CI.
 */
public class FakePreferencesDataStore : DataStore<Preferences> {
  private val state = MutableStateFlow(emptyPreferences())

  override val data: Flow<Preferences> = state

  override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
    transform(state.value).also { state.value = it }
}
