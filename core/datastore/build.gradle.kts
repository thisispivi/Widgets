plugins {
  alias(libs.plugins.pivi.android.library)
  alias(libs.plugins.pivi.hilt)
  alias(libs.plugins.kotlin.serialization)
}

android { namespace = "dev.pivi.widgets.core.datastore" }

dependencies {
  api(projects.core.model)
  api(libs.androidx.datastore.preferences)
  implementation(projects.core.common)
  implementation(libs.kotlinx.serialization.json)
  testImplementation(projects.core.testing)
}
