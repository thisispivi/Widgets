package dev.pivi.widgets.feature.health

import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.unit.ColorProvider
import androidx.health.connect.client.HealthConnectClient
import dev.pivi.widgets.core.common.firstResolvable
import dev.pivi.widgets.core.common.launchIntentFor
import dev.pivi.widgets.core.designsystem.R as DesignR
import dev.pivi.widgets.core.designsystem.SectionCard
import dev.pivi.widgets.core.designsystem.SectionStateContent
import dev.pivi.widgets.core.designsystem.WidgetIcon
import dev.pivi.widgets.core.designsystem.bodyStyle
import dev.pivi.widgets.core.model.Section
import dev.pivi.widgets.core.model.SectionState
import java.text.NumberFormat

/** Today's steps, active time and active calories; tapping opens the app the data came from. */
@Composable
public fun HealthSection(
  state: SectionState<HealthSummary>,
  modifier: GlanceModifier = GlanceModifier,
) {
  SectionStateContent(state, Section.Health, modifier) { summary ->
    val context = LocalContext.current
    val numbers = NumberFormat.getIntegerInstance()
    val steps = numbers.format(summary.steps)
    val minutes = context.getString(R.string.health_minutes, numbers.format(summary.activeMinutes))
    val calories = context.getString(R.string.health_kcal, numbers.format(summary.calories))
    val app =
      context.getString(
        if (summary.healthConnect) R.string.health_health_connect
        else R.string.health_samsung_health
      )
    val description = context.getString(R.string.health_description, steps, minutes, calories, app)
    SectionCard(
      modifier,
      onClick = openHealthApp(context, summary.healthConnect),
      contentDescription = description,
    ) {
      Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        /*
         * Each stat takes what its text needs and the gaps share the rest: equal thirds cut
         * "140 kcal" short at large text sizes while "21" steps left room unused.
         */
        Stat(DesignR.drawable.ic_h_directions_walk, StepsColor, steps)
        Spacer(GlanceModifier.defaultWeight())
        Stat(DesignR.drawable.ic_h_timer, ActiveTimeColor, minutes)
        Spacer(GlanceModifier.defaultWeight())
        Stat(DesignR.drawable.ic_h_local_fire_department, CaloriesColor, calories)
      }
    }
  }
}

/* A white Material glyph on a disc in Samsung Health's own color for the metric, as its widget. */
@Composable
private fun Stat(@DrawableRes icon: Int, color: Color, text: String) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(
      modifier =
        GlanceModifier.size(DISC.dp).background(ColorProvider(color)).cornerRadius((DISC / 2).dp),
      contentAlignment = Alignment.Center,
    ) {
      WidgetIcon(icon, size = (DISC - 8).dp, color = ColorProvider(Color.White))
    }
    Spacer(GlanceModifier.width(6.dp))
    Text(text = text, style = bodyStyle(bold = true), maxLines = 1)
  }
}

/* Samsung Health's metric colors, sampled from its home-screen widget: the brand, not the theme. */
private val StepsColor = Color(0xFF8FD83D)
private val ActiveTimeColor = Color(0xFF16C0FF)
private val CaloriesColor = Color(0xFFA130ED)
private const val DISC = 24

/* Health Connect has no launcher entry: Google Fit when installed, else Health Connect's screen. */
private fun openHealthApp(context: Context, healthConnect: Boolean): Action? {
  val intent =
    if (healthConnect) {
      context.firstResolvable(
        context.launchIntentFor(GOOGLE_FIT),
        Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS),
      )
    } else {
      context.launchIntentFor(SAMSUNG_HEALTH)
    }
  return intent?.let { actionStartActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private const val SAMSUNG_HEALTH = "com.sec.android.app.shealth"
private const val GOOGLE_FIT = "com.google.android.apps.fitness"
