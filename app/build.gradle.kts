plugins {
  alias(libs.plugins.pivi.android.application)
  alias(libs.plugins.pivi.android.compose)
  alias(libs.plugins.pivi.hilt)
  alias(libs.plugins.kotlin.serialization)
}

val appVersion = providers.gradleProperty("versionName").get()
val releaseKeystore = providers.environmentVariable("RELEASE_KEYSTORE").orNull

android {
  namespace = "dev.pivi.widgets"
  defaultConfig {
    applicationId = "dev.pivi.widgets"
    versionName = appVersion
    /* 1.2.3 becomes 10203: monotonic with SemVer as long as minor and patch stay below 100. */
    versionCode = appVersion.split('.').fold(0) { code, part -> code * 100 + part.toInt() }
  }
  signingConfigs {
    /* Only the Release workflow has the keystore; local release builds stay unsigned. */
    if (releaseKeystore != null) {
      create("release") {
        storeFile = file(releaseKeystore)
        storePassword = providers.environmentVariable("RELEASE_KEYSTORE_PASSWORD").get()
        keyAlias = providers.environmentVariable("RELEASE_KEY_ALIAS").get()
        keyPassword = providers.environmentVariable("RELEASE_KEY_PASSWORD").get()
      }
    }
  }
  buildTypes { release { signingConfig = signingConfigs.findByName("release") } }
}

tasks.named("preBuild") { dependsOn(":installGitHooks") }

dependencies {
  implementation(projects.core.common)
  implementation(projects.core.datastore)
  implementation(projects.core.designsystem)
  implementation(projects.core.model)
  implementation(projects.feature.alarms)
  implementation(projects.feature.calendar)
  implementation(projects.feature.health)
  implementation(projects.feature.smarthome)
  implementation(projects.feature.weather)
  implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.glance.appwidget)
  implementation(libs.androidx.hilt.work)
  implementation(libs.androidx.work.runtime)
  ksp(libs.androidx.hilt.compiler)
  testImplementation(projects.core.testing)
}
