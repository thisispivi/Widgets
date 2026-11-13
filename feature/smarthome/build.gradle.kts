plugins {
  alias(libs.plugins.pivi.android.feature)
  alias(libs.plugins.kotlin.serialization)
}

android { namespace = "dev.pivi.widgets.feature.smarthome" }

dependencies { implementation(libs.kotlinx.serialization.json) }
