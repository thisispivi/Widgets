plugins {
  alias(libs.plugins.pivi.android.feature)
  alias(libs.plugins.kotlin.serialization)
}

android { namespace = "dev.pivi.widgets.feature.weather" }

dependencies {
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.ktor.client.android)
  implementation(libs.ktor.client.content.negotiation)
  implementation(libs.ktor.serialization.kotlinx.json)
  testImplementation(libs.ktor.client.mock)
}
