plugins {
  alias(libs.plugins.pivi.android.library)
  alias(libs.plugins.pivi.android.compose)
}

android { namespace = "dev.pivi.widgets.core.designsystem" }

dependencies {
  api(projects.core.model)
  api(libs.androidx.glance.appwidget)
  implementation(libs.androidx.glance.material3)
  testImplementation(projects.core.testing)
}
