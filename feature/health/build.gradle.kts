plugins {
  alias(libs.plugins.pivi.android.feature)
  alias(libs.plugins.kotlin.serialization)
}

android { namespace = "dev.pivi.widgets.feature.health" }

dependencies {
  implementation(libs.androidx.health.connect)
  implementation(libs.kotlinx.serialization.json)
}
