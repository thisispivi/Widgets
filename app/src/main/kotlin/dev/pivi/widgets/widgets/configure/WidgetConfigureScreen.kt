package dev.pivi.widgets.widgets.configure

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pivi.widgets.R
import dev.pivi.widgets.core.designsystem.GlassCard
import dev.pivi.widgets.core.designsystem.PiviTheme
import dev.pivi.widgets.core.designsystem.PiviTopBar
import dev.pivi.widgets.core.designsystem.SectionLabel
import dev.pivi.widgets.core.designsystem.WidgetCorners
import dev.pivi.widgets.core.designsystem.WidgetFont
import dev.pivi.widgets.core.designsystem.WidgetPart
import dev.pivi.widgets.core.designsystem.WidgetStyle
import dev.pivi.widgets.core.designsystem.WidgetTheme

/** Resolves the view model for the widget the launcher passed in. */
@Composable
internal fun WidgetConfigureRoute(onSaved: () -> Unit, onCancel: () -> Unit) {
  val viewModel: WidgetConfigureViewModel = hiltViewModel()
  val state by viewModel.state.collectAsStateWithLifecycle()
  WidgetConfigureScreen(
    state = state,
    onChange = viewModel::update,
    onSave = { viewModel.save(onSaved) },
    onCancel = onCancel,
  )
}

/** Every style option of one widget, with a preview of the panel on top. */
@Composable
internal fun WidgetConfigureScreen(
  state: ConfigureUiState,
  onChange: (WidgetStyle) -> Unit,
  onSave: () -> Unit,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = { PiviTopBar(stringResource(R.string.configure_title), onBack = onCancel) },
  ) { padding ->
    val style = state.style ?: return@Scaffold
    Column(
      modifier =
        Modifier.padding(padding)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      StylePreview(style)
      Choice(
        R.string.configure_theme,
        WidgetTheme.entries,
        style.theme,
        { stringResource(it.label()) },
      ) {
        onChange(style.copy(theme = it))
      }
      ColorPicker(
        R.string.configure_accent,
        R.string.configure_accent_wallpaper,
        MaterialTheme.colorScheme.primary,
        style.accent,
      ) {
        onChange(style.copy(accent = it))
      }
      ColorPicker(
        R.string.configure_loading_color,
        R.string.configure_loading_color_accent,
        style.accent?.let(::Color) ?: MaterialTheme.colorScheme.primary,
        style.loadingColor,
      ) {
        onChange(style.copy(loadingColor = it))
      }
      Option(R.string.configure_opacity) {
        Slider(
          value = style.backgroundOpacity.toFloat(),
          onValueChange = { onChange(style.copy(backgroundOpacity = it.toInt())) },
          valueRange = 0f..100f,
          steps = OPACITY_STEPS,
        )
        Text(
          stringResource(R.string.configure_percent, style.backgroundOpacity),
          style = MaterialTheme.typography.bodySmall,
        )
      }
      Choice(
        R.string.configure_text_size,
        WidgetStyle.TextScales,
        style.textScale,
        { stringResource(R.string.configure_percent, it) },
      ) {
        onChange(style.copy(textScale = it))
      }
      Choice(
        R.string.configure_font,
        WidgetFont.entries,
        style.font,
        { stringResource(it.label()) },
      ) {
        onChange(style.copy(font = it))
      }
      Choice(
        R.string.configure_corners,
        WidgetCorners.entries,
        style.corners,
        { stringResource(it.label()) },
      ) {
        onChange(style.copy(corners = it))
      }
      if (state.parts.isNotEmpty()) {
        Option(R.string.configure_parts) {
          state.parts.forEach { part ->
            val shown = style.shows(part)
            Row(
              modifier =
                Modifier.fillMaxWidth().clickable {
                  onChange(
                    style.copy(parts = if (shown) style.parts - part else style.parts + part)
                  )
                },
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(checked = shown, onCheckedChange = null)
              Text(stringResource(part.label()))
            }
          }
        }
      }
      if (state.eventsPerDay && style.shows(WidgetPart.Calendar)) {
        Choice(
          R.string.configure_events_per_day,
          WidgetStyle.EventsPerDay,
          style.eventsPerDay,
          { it.toString() },
        ) {
          onChange(style.copy(eventsPerDay = it))
        }
      }
      Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.configure_save))
      }
    }
  }
}

/* The palette with a first swatch, [unsetColor], that clears the choice ([unsetLabel] names it). */
@Composable
private fun ColorPicker(
  @StringRes title: Int,
  @StringRes unsetLabel: Int,
  unsetColor: Color,
  selected: Int?,
  onPick: (Int?) -> Unit,
) {
  val names = stringArrayResource(R.array.configure_accent_names)
  Option(title) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Swatch(
        color = unsetColor,
        selected = selected == null,
        description = stringResource(unsetLabel),
      ) {
        onPick(null)
      }
      WidgetStyle.Accents.forEachIndexed { index, argb ->
        Swatch(Color(argb), selected == argb, names[index]) { onPick(argb) }
      }
    }
  }
}

/* 48dp targets around a 36dp disc; the selected one gets a ring, not only a different color. */
@Composable
private fun Swatch(color: Color, selected: Boolean, description: String, onClick: () -> Unit) {
  Box(
    modifier =
      Modifier.size(48.dp).clickable(role = Role.RadioButton, onClick = onClick).semantics {
        contentDescription = description
        this.selected = selected
      },
    contentAlignment = Alignment.Center,
  ) {
    Box(
      Modifier.size(36.dp)
        .then(
          if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
          else Modifier
        )
        .padding(if (selected) 5.dp else 0.dp)
        .background(color, CircleShape)
    )
  }
}

@Composable
private fun <T> Choice(
  title: Int,
  options: List<T>,
  selected: T,
  label: @Composable (T) -> String,
  onPick: (T) -> Unit,
) {
  Option(title) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      options.forEach { option ->
        FilterChip(
          selected = option == selected,
          onClick = { onPick(option) },
          label = { Text(label(option)) },
        )
      }
    }
  }
}

@Composable
private fun Option(title: Int, content: @Composable () -> Unit) {
  GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 16.dp) {
    SectionLabel(stringResource(title), Modifier.padding(bottom = 8.dp))
    content()
  }
}

private const val OPACITY_STEPS = 19

/** The dashboard's options in the default style. */
@Preview
@Composable
private fun WidgetConfigureScreenPreview() {
  PiviTheme {
    WidgetConfigureScreen(
      state = ConfigureUiState(WidgetStyle(), WidgetPart.entries, eventsPerDay = true),
      onChange = {},
      onSave = {},
      onCancel = {},
    )
  }
}

/** A dark, square, serif widget with a custom accent. */
@Preview
@Composable
private fun WidgetConfigureCustomPreview() {
  PiviTheme {
    WidgetConfigureScreen(
      state =
        ConfigureUiState(
          WidgetStyle(
            theme = WidgetTheme.Dark,
            accent = WidgetStyle.Accents[4],
            backgroundOpacity = 80,
            font = WidgetFont.Serif,
            corners = WidgetCorners.None,
          )
        ),
      onChange = {},
      onSave = {},
      onCancel = {},
    )
  }
}
