package dev.pivi.widgets.core.designsystem

import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescriptionEqualTo
import androidx.glance.testing.unit.hasText
import androidx.glance.text.Text
import androidx.test.core.app.ApplicationProvider
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import kotlin.time.Duration.Companion.seconds
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SectionStateContentTest {
  @Test
  fun `loading shows the placeholder`() =
    render(SectionState.Loading) {
      onNode(hasContentDescriptionEqualTo("Loading…")).assertExists()
    }

  @Test
  fun `needs setup names the fix and is described for TalkBack`() =
    render(SectionState.NeedsSetup(Section.Calendar)) {
      onNode(hasContentDescriptionEqualTo("Allow calendar access")).assertExists()
    }

  @Test
  fun `error shows its message`() =
    render(SectionState.Error("No connection")) {
      onNode(hasText("No connection")).assertExists()
    }

  @Test
  fun `ready renders the content`() =
    render(SectionState.Ready("14°")) {
      onNode(hasText("14°")).assertExists()
    }

  private fun render(
    state: SectionState<String>,
    assertions: androidx.glance.appwidget.testing.unit.GlanceAppWidgetUnitTest.() -> Unit,
  ) =
    runGlanceAppWidgetUnitTest(timeout = 10.seconds) {
      setContext(ApplicationProvider.getApplicationContext())
      provideComposable { SectionStateContent(state, Section.Calendar) { Text(it) } }
      assertions()
    }
}
