package dev.pivi.widgets.gallery

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pivi.widgets.R
import dev.pivi.widgets.core.designsystem.GlassCard
import dev.pivi.widgets.core.designsystem.PiviTheme
import dev.pivi.widgets.core.designsystem.R as DesignR
import dev.pivi.widgets.core.designsystem.ScreenHeader
import dev.pivi.widgets.core.designsystem.StatusPill
import dev.pivi.widgets.core.designsystem.Tone
import dev.pivi.widgets.widgets.configure.WidgetConfigureActivity
import kotlinx.coroutines.launch

/** The gallery with its view model; it re-reads the placed widgets whenever it comes back. */
@Composable
internal fun GalleryRoute(contentPadding: PaddingValues) {
  val context = LocalContext.current
  val viewModel: GalleryViewModel = hiltViewModel()
  val state by viewModel.state.collectAsStateWithLifecycle()
  LifecycleResumeEffect(Unit) {
    viewModel.reload()
    onPauseOrDispose {}
  }
  GalleryScreen(
    state = state,
    contentPadding = contentPadding,
    onPin = viewModel::pin,
    onCustomize = { id ->
      context.startActivity(
        Intent(context, WidgetConfigureActivity::class.java)
          .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
      )
    },
  )
}

/**
 * The showroom: one widget at a time on a home screen of the wallpaper's color, swiped through like
 * the launcher's own picker, with its name, size, what it shows, and the buttons that place it or
 * open the style of each copy already placed. A row of names under it jumps to any widget.
 */
@Composable
internal fun GalleryScreen(
  state: GalleryUiState,
  contentPadding: PaddingValues,
  onPin: (ComponentName) -> Unit,
  onCustomize: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val pager = rememberPagerState { state.items.size }
  val placed = state.items.sumOf { it.placed.size }
  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    ScreenHeader(
      title = stringResource(R.string.tab_widgets),
      subtitle =
        if (placed == 0) stringResource(R.string.gallery_intro)
        else pluralStringResource(R.plurals.gallery_placed_count, placed, placed),
    )
    if (state.items.isEmpty()) return@Column
    HorizontalPager(
      state = pager,
      pageSpacing = 16.dp,
      modifier = Modifier.fillMaxWidth(),
    ) { page ->
      HomeScreen(state.items[page], state.grid)
    }
    Dots(pager, state.items)
    /* The card under the widget follows the swipe with a cross-fade, resizing to the new text. */
    AnimatedContent(
      targetState = state.items[pager.currentPage],
      transitionSpec = { fadeIn() togetherWith fadeOut() },
      contentKey = { it.provider },
      label = "details",
    ) { item ->
      Details(item, state.canPin, onPin, onCustomize)
    }
  }
}

/*
 * A home screen in the wallpaper's color with the widget on it as the launcher draws it: laid out
 * at its size on the grid and drawn at the launcher's scale, so text and layout keep their
 * home-screen proportions, then shrunk further as one picture only when it does not fit.
 * Decorative: the details below say what the widget is, so TalkBack skips the drawn copy of it.
 */
@Composable
private fun HomeScreen(item: GalleryItem, grid: LauncherGrid?) {
  val scheme = MaterialTheme.colorScheme
  BoxWithConstraints(
    modifier =
      Modifier.fillMaxWidth()
        .height(SCREEN_HEIGHT)
        .clip(RoundedCornerShape(36.dp))
        .background(
          Brush.verticalGradient(listOf(scheme.primaryContainer, scheme.surfaceContainerLowest))
        )
        .clearAndSetSemantics {},
    contentAlignment = Alignment.Center,
  ) {
    val preview = item.preview ?: return@BoxWithConstraints
    if (grid == null) return@BoxWithConstraints
    val size = DpSize(grid.cell.width * item.columns, grid.cell.height * item.rows)
    val scale =
      minOf(
        grid.scale,
        (maxWidth - SCREEN_PADDING * 2) / size.width,
        (maxHeight - SCREEN_PADDING * 2) / size.height,
      )
    WidgetPreview(
      preview,
      Modifier.requiredSize(size).graphicsLayer {
        scaleX = scale
        scaleY = scale
        shape = WidgetShape
        clip = true
      },
    )
  }
}

/*
 * One dot per widget, the current one a wider pill in the accent. Each is a 48dp target that pages
 * to its widget and is named after it, so TalkBack can jump without swiping.
 */
@Composable
private fun Dots(pager: PagerState, items: List<GalleryItem>) {
  val scope = rememberCoroutineScope()
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    items.forEachIndexed { index, item ->
      val selected = index == pager.currentPage
      val width by animateDpAsState(if (selected) DOT_SELECTED else DOT, label = "dot")
      val color by
        animateColorAsState(
          if (selected) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.outlineVariant,
          label = "dot",
        )
      Box(
        modifier =
          Modifier.size(width = DOT_TARGET_WIDTH, height = DOT_TARGET_HEIGHT)
            .clickable(onClickLabel = item.label) {
              scope.launch { pager.animateScrollToPage(index) }
            }
            .semantics {
              contentDescription = item.label
              this.selected = selected
            },
        contentAlignment = Alignment.Center,
      ) {
        Box(Modifier.size(width = width, height = DOT).background(color, CircleShape))
      }
    }
  }
}

@Composable
private fun Details(
  item: GalleryItem,
  canPin: Boolean,
  onPin: (ComponentName) -> Unit,
  onCustomize: (Int) -> Unit,
) {
  GlassCard(modifier = Modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = item.label,
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.weight(1f),
      )
      StatusPill(stringResource(R.string.gallery_size, item.columns, item.rows), Tone.Neutral)
    }
    Text(
      text = item.description,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(top = 6.dp),
    )
    if (item.placed.isNotEmpty()) {
      StatusPill(
        pluralStringResource(R.plurals.gallery_on_home, item.placed.size, item.placed.size),
        Tone.Positive,
        Modifier.padding(top = 10.dp),
      )
    }
    FlowRow(
      modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      item.placed.forEachIndexed { index, id ->
        FilledTonalButton(onClick = { onCustomize(id) }) {
          Text(
            if (item.placed.size == 1) stringResource(R.string.gallery_customize)
            else stringResource(R.string.gallery_customize_copy, index + 1)
          )
        }
      }
      if (canPin) {
        Button(onClick = { onPin(item.provider) }) {
          Icon(
            painterResource(DesignR.drawable.ic_add),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Text(stringResource(R.string.gallery_add), Modifier.padding(start = 8.dp))
        }
      }
    }
  }
}

/* The launcher's own preview, drawn by RemoteViews as the picker does. */
@Composable
private fun WidgetPreview(views: RemoteViews, modifier: Modifier) {
  AndroidView(
    factory = { FrameLayout(it) },
    update = { frame ->
      frame.removeAllViews()
      frame.addView(views.apply(frame.context, frame))
    },
    modifier = modifier,
  )
}

private val SCREEN_HEIGHT = 540.dp
private val SCREEN_PADDING = 16.dp
private val WidgetShape = RoundedCornerShape(24.dp)
private val DOT = 8.dp
private val DOT_SELECTED = 22.dp
private val DOT_TARGET_WIDTH = 28.dp
private val DOT_TARGET_HEIGHT = 48.dp

/** A widget without a preview, placed once. */
@Preview
@Composable
private fun GalleryScreenPreview() {
  PiviTheme {
    GalleryScreen(
      state =
        GalleryUiState(
          items =
            listOf(
              GalleryItem(
                provider = ComponentName("dev.pivi.widgets", "Dashboard"),
                label = "Dashboard",
                description = "Clock, weather, light, calendar and today's activity.",
                columns = 6,
                rows = 6,
                preview = null,
                placed = listOf(1),
              )
            ),
          canPin = true,
          grid = LauncherGrid(DpSize(85.dp, 123.dp), scale = 0.71f),
        ),
      contentPadding = PaddingValues(16.dp),
      onPin = {},
      onCustomize = {},
    )
  }
}
