package dev.pivi.widgets.widgets.dashboard

import android.app.Application
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescriptionEqualTo
import androidx.test.core.app.ApplicationProvider
import kotlin.time.Duration.Companion.seconds
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/* A plain Application: the real one schedules work and publishes previews on start. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DashboardContentTest {
  @Test
  fun `the clock is a described tap target at every size`() {
    for (size in listOf(DashboardWidget.Small, DashboardWidget.Medium, DashboardWidget.Large)) {
      runGlanceAppWidgetUnitTest(timeout = 10.seconds) {
        setContext(ApplicationProvider.getApplicationContext())
        setAppWidgetSize(size)
        provideComposable { DashboardContent(DashboardState()) {} }
        onNode(hasContentDescriptionEqualTo("Open the clock")).assertExists()
      }
    }
  }
}
