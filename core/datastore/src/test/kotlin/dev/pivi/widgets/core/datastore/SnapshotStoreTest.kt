package dev.pivi.widgets.core.datastore

import dev.pivi.widgets.core.testing.FakePreferencesDataStore
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.serializer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapshotStoreTest {
  private val store = SnapshotStore(FakePreferencesDataStore())

  @Test
  fun `saving the same snapshot again reports no change, so the widget is not redrawn`() = runTest {
    assertTrue(store.save("light", Int.serializer(), 1))
    assertFalse(store.save("light", Int.serializer(), 1))
    assertTrue(store.save("light", Int.serializer(), 2))
  }
}
