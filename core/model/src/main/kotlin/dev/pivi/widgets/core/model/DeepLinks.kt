package dev.pivi.widgets.core.model

/**
 * The app's deep-link URIs. Widgets live in modules that cannot see the app's activity class, so
 * they open screens by URI and the nav graph matches the same strings.
 */
public object DeepLinks {
  /** The scheme `MainActivity` registers for. */
  public const val SCHEME: String = "piviwidgets"

  /** Onboarding, scrolled to one section's row. */
  public const val ONBOARDING: String = "$SCHEME://onboarding"

  /**
   * Onboarding for [section]; a query parameter, because type-safe routes put optional ones there.
   */
  public fun onboarding(section: Section): String = "$ONBOARDING?section=${section.name}"
}
