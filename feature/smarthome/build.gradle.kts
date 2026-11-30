plugins {
  alias(libs.plugins.pivi.android.feature)
  alias(libs.plugins.kotlin.serialization)
}

android { namespace = "dev.pivi.widgets.feature.smarthome" }

dependencies {
  implementation(libs.androidx.hilt.work)
  implementation(libs.androidx.work.runtime)
  implementation(libs.kotlinx.serialization.json)
  ksp(libs.androidx.hilt.compiler)
}
