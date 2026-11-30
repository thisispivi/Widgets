package dev.pivi.widgets.settings

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class BuildLineTest {
  @Test
  fun `joins version, commit and the localized date`() {
    assertEquals(
      "v3.1.0 · abc1234 · Nov 30, 2026",
      buildLine("3.1.0", "abc1234", "2026-11-30", Locale.US),
    )
  }

  @Test
  fun `leaves out what the build did not know`() {
    assertEquals("v3.1.0", buildLine("3.1.0", "", "", Locale.US))
  }
}
