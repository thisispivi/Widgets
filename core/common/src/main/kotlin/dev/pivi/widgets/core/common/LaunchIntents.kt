package dev.pivi.widgets.core.common

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/**
 * The first of [intents] that some installed app can open, for taps that prefer one app and fall
 * back to another. Each package or action checked here must be listed under `<queries>` in the
 * manifest of the module that asks, or Android hides it from this check.
 */
public fun Context.firstResolvable(vararg intents: Intent?): Intent? =
  intents.filterNotNull().firstOrNull {
    packageManager.resolveActivity(it, PackageManager.ResolveInfoFlags.of(0)) != null
  }

/** The launcher intent of [packageName], or `null` when it is not installed. */
public fun Context.launchIntentFor(packageName: String): Intent? =
  packageManager.getLaunchIntentForPackage(packageName)
