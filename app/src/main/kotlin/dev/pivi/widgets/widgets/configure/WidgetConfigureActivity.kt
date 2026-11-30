package dev.pivi.widgets.widgets.configure

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import dev.pivi.widgets.core.designsystem.PiviTheme

/**
 * The screen the launcher opens when a widget is placed or reconfigured. Configuration is optional
 * (`configuration_optional`), so cancelling still leaves the widget in its default style.
 */
@AndroidEntryPoint
public class WidgetConfigureActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val id =
      intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
    val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
    setResult(RESULT_CANCELED, result)
    /*
     * Exported for the launcher, so any app can start it: only a widget of this app is styled, and
     * an id that belongs to someone else's widget, or to none, closes the screen.
     */
    val provider = AppWidgetManager.getInstance(this).getAppWidgetInfo(id)?.provider
    if (provider?.packageName != packageName) {
      finish()
      return
    }
    enableEdgeToEdge()
    setContent {
      PiviTheme {
        WidgetConfigureRoute(
          onSaved = {
            setResult(RESULT_OK, result)
            finish()
          },
          onCancel = ::finish,
        )
      }
    }
  }
}
