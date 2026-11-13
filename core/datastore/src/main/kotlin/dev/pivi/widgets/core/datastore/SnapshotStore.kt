package dev.pivi.widgets.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * The last good snapshot of each data source (weather, health, light), so the widget always has
 * something to draw and a failed refresh keeps the previous data. Snapshots are JSON under one key
 * each; a feature owns its key and its serializable type.
 */
public class SnapshotStore(private val store: DataStore<Preferences>) {
  /** The snapshot under [key], or `null` when there is none yet. */
  public fun <T> flow(key: String, serializer: KSerializer<T>): Flow<T?> =
    store.data.map { prefs ->
      prefs[stringPreferencesKey(key)]?.let {
        /* A snapshot written by an older build with another shape counts as no snapshot. */
        try {
          json.decodeFromString(serializer, it)
        } catch (_: SerializationException) {
          null
        } catch (_: IllegalArgumentException) {
          null
        }
      }
    }

  /** Replaces the snapshot under [key]. */
  public suspend fun <T> save(key: String, serializer: KSerializer<T>, value: T) {
    store.edit { it[stringPreferencesKey(key)] = json.encodeToString(serializer, value) }
  }

  private companion object {
    val json = Json { ignoreUnknownKeys = true }
  }
}
