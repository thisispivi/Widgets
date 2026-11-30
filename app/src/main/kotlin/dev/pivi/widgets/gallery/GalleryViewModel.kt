package dev.pivi.widgets.gallery

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pivi.widgets.core.common.IoDispatcher
import dev.pivi.widgets.core.common.catchingCancellable
import dev.pivi.widgets.widgets.WidgetRefresher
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
 * @property preview the widget drawn with the owner's data, or its static preview layout when that
 *   fails; `null` when there is neither.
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
 * How the launcher draws widgets.
 *
 * @property cell one grid cell as the widget is laid out, in dp.
 * @property scale the factor the launcher draws that layout at; One UI shrinks widgets below 1.
 */
internal data class LauncherGrid(val cell: DpSize, val scale: Float)

/**
 * The gallery's content.
 *
 * @property canPin the launcher accepts "add to home screen" requests from apps.
 * @property grid the launcher's grid, so a preview is drawn as the home screen draws it; `null`
 *   until loaded.
 */
internal data class GalleryUiState(
  val items: List<GalleryItem> = emptyList(),
  val canPin: Boolean = false,
  val grid: LauncherGrid? = null,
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
  private val refresher: WidgetRefresher,
) : ViewModel() {
  private val manager = AppWidgetManager.getInstance(context)
  private val mutableState = MutableStateFlow(GalleryUiState())

  val state: StateFlow<GalleryUiState> = mutableState.asStateFlow()

  /** Re-reads the widgets: after the owner placed one, or came back from the launcher. */
  fun reload() {
    viewModelScope.launch {
      mutableState.value =
        withContext(io) {
          val providers = manager.getInstalledProvidersForPackage(context.packageName, null)
          GalleryUiState(
            items = providers.map { it.toItem() },
            canPin = manager.isRequestPinAppWidgetSupported,
            grid = providers.firstNotNullOfOrNull { it.placedGrid() } ?: estimatedGrid(),
          )
        }
    }
  }

  /** Asks the launcher to place [provider]; it shows its own confirmation. */
  fun pin(provider: ComponentName) {
    manager.requestPinAppWidget(provider, null, null)
  }

  private suspend fun AppWidgetProviderInfo.toItem(): GalleryItem {
    val placed = manager.getAppWidgetIds(provider).toList()
    return GalleryItem(
      provider = provider,
      label = loadLabel(context.packageManager),
      description = loadDescription(context)?.toString().orEmpty(),
      columns = targetCellWidth,
      rows = targetCellHeight,
      preview = preview(placed.firstOrNull()),
      placed = placed,
    )
  }

  /*
   * The launcher reports a placed widget's size in dp: portrait is the minimum width by the maximum
   * height. Divided by its span, that is the grid's cell. One UI also reports the span it really
   * has, and lays the widget out at that size before shrinking it by its resize ratio; other
   * launchers report neither, so the default span and no shrinking stand in.
   */
  private fun AppWidgetProviderInfo.placedGrid(): LauncherGrid? =
    manager.getAppWidgetIds(provider).firstOrNull()?.let { id ->
      val options = manager.getAppWidgetOptions(id)
      val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
      val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
      val columns = options.getInt(ONE_UI_COLUMNS, targetCellWidth).coerceAtLeast(1)
      val rows = options.getInt(ONE_UI_ROWS, targetCellHeight).coerceAtLeast(1)
      LauncherGrid(
          cell = DpSize((width.toFloat() / columns).dp, (height.toFloat() / rows).dp),
          scale = options.getFloat(ONE_UI_RESIZE_RATIO, 1f),
        )
        .takeIf { width > 0 && height > 0 }
    }

  /* shortcut: without a placed widget, six columns across most of the screen at full scale, which
   * One UI draws at a different scale; upgrade if previews look off before anything is placed. */
  private fun estimatedGrid(): LauncherGrid {
    val width = context.resources.configuration.screenWidthDp * GRID_SHARE / GRID_COLUMNS
    return LauncherGrid(DpSize(width.dp, (width * CELL_ASPECT).dp), scale = 1f)
  }

  /* A placed widget is drawn as its first copy, so the gallery shows it as the home screen does. */
  private suspend fun AppWidgetProviderInfo.preview(placed: Int?): RemoteViews? =
    catchingCancellable { refresher.preview(this, placed) }.getOrNull()
      ?: previewLayout.takeIf { it != 0 }?.let { RemoteViews(context.packageName, it) }
}

/* One UI's options for a placed widget's span and the factor it draws the widget at. */
private const val ONE_UI_COLUMNS = "semAppWidgetColumnSpan"
private const val ONE_UI_ROWS = "semAppWidgetRowSpan"
private const val ONE_UI_RESIZE_RATIO = "hsResizeRatio"

/* One UI's grid on the test phone: 6 columns of 61 x 88 dp across 411 dp. */
private const val GRID_COLUMNS = 6
private const val GRID_SHARE = 0.89f
private const val CELL_ASPECT = 1.44f
