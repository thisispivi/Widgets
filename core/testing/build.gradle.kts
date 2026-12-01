plugins { alias(libs.plugins.pivi.android.library) }

android { namespace = "dev.pivi.widgets.core.testing" }

/* `api`, so one testImplementation(project(":core:testing")) gives a module the whole test stack. */
dependencies {
  constraints {
    api(libs.guava) { because("GHSA-xxph-c9ww-hj94 in Robolectric's transitive Guava") }
  }
  api(projects.core.model)
  api(libs.androidx.datastore.preferences)
  api(libs.androidx.glance.appwidget.testing)
  api(libs.androidx.glance.testing)
  api(libs.androidx.test.core)
  api(libs.junit)
  api(libs.kotlinx.coroutines.test)
  api(libs.robolectric)
  api(libs.turbine)
}
