plugins {
  alias(libs.plugins.pivi.android.library)
  alias(libs.plugins.pivi.hilt)
}

android { namespace = "dev.pivi.widgets.core.common" }

dependencies { testImplementation(projects.core.testing) }
