package dev.pivi.widgets.feature.health

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.Alignment
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxWidth
import dev.pivi.widgets.core.common.launchIntentFor
import dev.pivi.widgets.core.designsystem.IconText
import dev.pivi.widgets.core.designsystem.R as DesignR
import dev.pivi.widgets.core.designsystem.SectionCard
import dev.pivi.widgets.core.designsystem.SectionStateContent
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import java.text.NumberFormat

/** Today's steps, active time and calories; tapping opens Samsung Health. */
@Composable
public fun HealthSection(
  state: SectionState<HealthSummary>,
  modifier: GlanceModifier = GlanceModifier,
) {
  SectionStateContent(state, Section.Health, modifier) { summary ->
    val context = LocalContext.current
    val numbers = NumberFormat.getIntegerInstance()
    val steps = numbers.format(summary.steps)
    val calories =
      context.getString(
        if (summary.caloriesAreTotal) R.string.health_kcal_total else R.string.health_kcal,
        numbers.format(summary.calories),
      )
    val minutes = context.getString(R.string.health_minutes, numbers.format(summary.activeMinutes))
    val description = context.getString(R.string.health_description, steps, minutes, calories)
    SectionCard(modifier, onClick = openSamsungHealth(context), contentDescription = description) {
      /* One row across the widget's full width, now that it has the footer to itself. */
      Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconText(DesignR.drawable.ic_h_steps, steps, GlanceModifier.defaultWeight(), colored = true)
        IconText(
          DesignR.drawable.ic_h_active,
          minutes,
          GlanceModifier.defaultWeight(),
          colored = true,
        )
        IconText(
          DesignR.drawable.ic_h_calories,
          calories,
          GlanceModifier.defaultWeight(),
          colored = true,
        )
      }
    }
  }
}

private fun openSamsungHealth(context: Context): Action? =
  context.launchIntentFor(SAMSUNG_HEALTH)?.let {
    actionStartActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
  }

private const val SAMSUNG_HEALTH = "com.sec.android.app.shealth"
