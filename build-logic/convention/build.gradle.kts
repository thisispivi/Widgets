plugins { `kotlin-dsl` }

group = "dev.pivi.widgets.buildlogic"

dependencies {
  compileOnly(libs.android.gradlePlugin)
  compileOnly(libs.compose.gradlePlugin)
  compileOnly(libs.kotlin.gradlePlugin)
  compileOnly(libs.room.gradlePlugin)
  implementation(libs.detekt.gradlePlugin)
  implementation(libs.spotless.gradlePlugin)
}

gradlePlugin {
  plugins {
    register("androidApplication") {
      id = "pivi.android.application"
      implementationClass = "AndroidApplicationConventionPlugin"
    }
    register("androidCompose") {
      id = "pivi.android.compose"
      implementationClass = "AndroidComposeConventionPlugin"
    }
    register("androidFeature") {
      id = "pivi.android.feature"
      implementationClass = "AndroidFeatureConventionPlugin"
    }
    register("androidLibrary") {
      id = "pivi.android.library"
      implementationClass = "AndroidLibraryConventionPlugin"
    }
    register("detekt") {
      id = "pivi.detekt"
      implementationClass = "DetektConventionPlugin"
    }
    register("hilt") {
      id = "pivi.hilt"
      implementationClass = "HiltConventionPlugin"
    }
    register("jvmLibrary") {
      id = "pivi.jvm.library"
      implementationClass = "JvmLibraryConventionPlugin"
    }
    register("room") {
      id = "pivi.room"
      implementationClass = "RoomConventionPlugin"
    }
    register("spotless") {
      id = "pivi.spotless"
      implementationClass = "SpotlessConventionPlugin"
    }
  }
}
