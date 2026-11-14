package dev.pivi.widgets.gallery

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pivi.widgets.R
import dev.pivi.widgets.core.designsystem.GlassCard
import dev.pivi.widgets.core.designsystem.PiviTheme
import dev.pivi.widgets.core.designsystem.R as DesignR
import dev.pivi.widgets.widgets.configure.WidgetConfigureActivity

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
 * The showcase: every widget as a glass card with its live preview, its size, what it shows, a
 * button that places it, and one per placed copy that opens its style.
 */
@Composable
internal fun GalleryScreen(
  state: GalleryUiState,
  contentPadding: PaddingValues,
  onPin: (ComponentName) -> Unit,
  onCustomize: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Text(
        stringResource(R.string.gallery_intro),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    items(state.items, key = { it.provider.className }) { item ->
      WidgetCard(item, state.canPin, onPin, onCustomize)
    }
  }
}

@Composable
private fun WidgetCard(
  item: GalleryItem,
  canPin: Boolean,
  onPin: (ComponentName) -> Unit,
  onCustomize: (Int) -> Unit,
) {
  GlassCard(modifier = Modifier.fillMaxWidth()) {
    if (item.preview != null) {
      /*
       * The widget's own shape: as wide as its columns allow (a 1x1 is not stretched across the
       * card) and as tall as its cells make it, so the preview is laid out the way the launcher
       * lays out the widget instead of being squeezed.
       */
      Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        WidgetPreview(
          item.preview,
          Modifier.fillMaxWidth((item.columns / FULL_ROW).coerceIn(MIN_WIDTH, 1f))
            .aspectRatio((item.columns * CELL_WIDTH) / (item.rows * CELL_HEIGHT))
            .clip(RoundedCornerShape(20.dp)),
        )
      }
    }
    Text(
      text = item.label,
      style = MaterialTheme.typography.titleLarge,
      modifier = Modifier.padding(top = 12.dp),
    )
    Text(
      text = stringResource(R.string.gallery_size, item.columns, item.rows),
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
    )
    Text(
      text = item.description,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(
      modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      item.placed.forEachIndexed { index, id ->
        OutlinedButton(onClick = { onCustomize(id) }) {
          Text(
            if (item.placed.size == 1) stringResource(R.string.gallery_customize)
            else stringResource(R.string.gallery_customize_copy, index + 1)
          )
        }
      }
      if (canPin) {
        FilledTonalButton(onClick = { onPin(item.provider) }) {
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

/*
 * The launcher's own preview, drawn by RemoteViews as the picker does. Decorative: the card's
 * text says what the widget is, so TalkBack skips the drawn copy of it.
 */
@Composable
private fun WidgetPreview(views: RemoteViews, modifier: Modifier) {
  Box(modifier.clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
    AndroidView(
      factory = { FrameLayout(it) },
      update = { frame ->
        frame.removeAllViews()
        frame.addView(views.apply(frame.context, frame))
      },
      modifier = Modifier.fillMaxSize(),
    )
  }
}

/* A launcher cell on the phone's 6-column grid, in dp: 6x6 is about 350 x 420. */
private const val CELL_WIDTH = 58f
private const val CELL_HEIGHT = 70f
private const val FULL_ROW = 6f
private const val MIN_WIDTH = 0.45f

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
        ),
      contentPadding = PaddingValues(16.dp),
      onPin = {},
      onCustomize = {},
    )
  }
}
