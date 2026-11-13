package dev.pivi.widgets.core.model

/**
 * The app's deep-link URIs. Widgets and notifications live in modules that cannot see the app's
 * activity class, so they open screens by URI and the nav graph matches the same strings.
 */
public object DeepLinks {
  /** The scheme `MainActivity` registers for. */
  public const val SCHEME: String = "piviwidgets"

  /** Onboarding, scrolled to one section's row. */
  public const val ONBOARDING: String = "$SCHEME://onboarding"

  /** The alarm list. */
  public const val ALARMS: String = "$SCHEME://alarms"

  /** The editor for one alarm; the nav graph adds `?id=`. */
  public const val ALARM_EDITOR: String = "$SCHEME://alarm"

  /**
   * Onboarding for [section]; a query parameter, because type-safe routes put optional ones there.
   */
  public fun onboarding(section: Section): String = "$ONBOARDING?section=${section.name}"

  /** The editor for the alarm with [id]. */
  public fun alarmEditor(id: Long): String = "$ALARM_EDITOR?id=$id"
}
