package dev.pivi.widgets.core.common

/**
 * Asks every placed widget to redraw. Features call it after a widget action changes their data;
 * the app implements it, because only the app knows which widgets exist. This is the one interface
 * here that exists for dependency direction, not for a second implementation.
 */
public fun interface RefreshWidgets {
  /** Redraws every widget from the repositories' current state. */
  public suspend fun refresh()
}
