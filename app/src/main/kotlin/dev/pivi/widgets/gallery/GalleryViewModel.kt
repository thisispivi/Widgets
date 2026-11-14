package dev.pivi.widgets.gallery

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.widget.RemoteViews
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.core.common.IoDispatcher
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * One widget the app offers, as the gallery shows it.
 *
 * @property preview the picker preview: the one generated with the owner's data on Android 15+,
 *   otherwise the static preview layout; `null` when the launcher has neither.
 * @property placed the ids of this widget's copies on the home screen, for "Customize".
 */
internal data class GalleryItem(
  val provider: ComponentName,
  val label: String,
  val description: String,
  val columns: Int,
  val rows: Int,
  val preview: RemoteViews?,
  val placed: List<Int>,
)

/**
 * The gallery's content.
 *
 * @property canPin the launcher accepts "add to home screen" requests from apps.
 */
internal data class GalleryUiState(
  val items: List<GalleryItem> = emptyList(),
  val canPin: Boolean = false,
)

/**
 * Every widget the app declares, read from the system's own list, so a new widget shows up here
 * without being listed twice.
 */
@HiltViewModel
internal class GalleryViewModel
@Inject
constructor(
  @param:ApplicationContext private val context: Context,
  @param:IoDispatcher private val io: CoroutineDispatcher,
) : ViewModel() {
  private val manager = AppWidgetManager.getInstance(context)
  private val mutableState = MutableStateFlow(GalleryUiState())

  val state: StateFlow<GalleryUiState> = mutableState.asStateFlow()

  /** Re-reads the widgets: after the owner placed one, or came back from the launcher. */
  fun reload() {
    viewModelScope.launch {
      mutableState.value =
        withContext(io) {
          GalleryUiState(
            items =
              manager.getInstalledProvidersForPackage(context.packageName, null).map {
                it.toItem()
              },
            canPin = manager.isRequestPinAppWidgetSupported,
          )
        }
    }
  }

  /** Asks the launcher to place [provider]; it shows its own confirmation. */
  fun pin(provider: ComponentName) {
    manager.requestPinAppWidget(provider, null, null)
  }

  private fun AppWidgetProviderInfo.toItem() =
    GalleryItem(
      provider = provider,
      label = loadLabel(context.packageManager),
      description = loadDescription(context)?.toString().orEmpty(),
      columns = targetCellWidth,
      rows = targetCellHeight,
      preview = preview(),
      placed = manager.getAppWidgetIds(provider).toList(),
    )

  private fun AppWidgetProviderInfo.preview(): RemoteViews? {
    val generated =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        manager.getWidgetPreview(
          provider,
          profile,
          AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
        )
      } else {
        null
      }
    return generated
      ?: previewLayout.takeIf { it != 0 }?.let { RemoteViews(context.packageName, it) }
  }
}
