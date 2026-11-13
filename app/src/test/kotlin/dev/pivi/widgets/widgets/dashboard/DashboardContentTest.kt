package dev.pivi.widgets.widgets.dashboard

import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescriptionEqualTo
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DashboardContentTest {
  @Test
  fun `the clock is a described tap target at every size`() {
    for (size in listOf(DashboardWidget.Small, DashboardWidget.Medium, DashboardWidget.Large)) {
      runGlanceAppWidgetUnitTest {
        setContext(ApplicationProvider.getApplicationContext())
        setAppWidgetSize(size)
        provideComposable { DashboardContent() }
        onNode(hasContentDescriptionEqualTo("Open the clock")).assertExists()
      }
    }
  }
}
