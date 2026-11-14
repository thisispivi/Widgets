package dev.pivi.widgets.core.model

/**
 * The widget sections, in the order the accounts screen lists them. Each one is fixed by its own
 * row.
 */
public enum class Section {
  Weather,
  Calendar,
  Health,
  Light,
  Mail,
}

/**
 * What every widget section renders. Repositories produce it, so a section never decides on its own
 * whether it has data; an exhaustive `when` over it makes a missing state a compile error.
 */
public sealed interface SectionState<out T> {
  /** Nothing to show yet: the first read or fetch has not finished. */
  public data object Loading : SectionState<Nothing>

  /** The data to render. */
  public data class Ready<out T>(val value: T) : SectionState<T>

  /**
   * A permission or setting is missing; tapping the section opens the accounts screen on [section].
   */
  public data class NeedsSetup(val section: Section) : SectionState<Nothing>

  /** Reading failed and there is no earlier snapshot to fall back to. */
  public data class Error(val message: String) : SectionState<Nothing>
}
