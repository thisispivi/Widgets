package dev.pivi.widgets.core.common

import java.time.ZoneId
import java.util.TimeZone
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommonTest {
  @Test
  fun `the clock follows a time zone change without being recreated`() {
    val original = TimeZone.getDefault()
    try {
      TimeZone.setDefault(TimeZone.getTimeZone("Europe/Rome"))
      assertEquals(ZoneId.of("Europe/Rome"), CurrentZoneClock.zone)
      TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))
      assertEquals(ZoneId.of("Asia/Tokyo"), CurrentZoneClock.zone)
    } finally {
      TimeZone.setDefault(original)
    }
  }

  @Test
  fun `failures become a result`() = runTest {
    val result = catchingCancellable { error("offline") }
    assertTrue(result.isFailure)
  }

  @Test(expected = CancellationException::class)
  fun `cancellation is not swallowed`() = runTest {
    catchingCancellable { throw CancellationException("cancelled") }
  }
}
