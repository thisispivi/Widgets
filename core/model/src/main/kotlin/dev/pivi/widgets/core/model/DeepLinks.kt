package dev.pivi.widgets.core.model

/**
 * The app's deep-link URIs. Widgets live in modules that cannot see the app's activity class, so
 * they open screens by URI and the nav graph matches the same strings.
 */
public object DeepLinks {
  /** The scheme `MainActivity` registers for. */
  public const val SCHEME: String = "piviwidgets"

  /** The accounts screen, with one section's row highlighted. */
  public const val ACCOUNTS: String = "$SCHEME://accounts"

  /**
   * The accounts screen for [section]; a query parameter, because type-safe routes put optional
   * ones there.
   */
  public fun accounts(section: Section): String = "$ACCOUNTS?section=${section.name}"
}
