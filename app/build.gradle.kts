plugins {
  alias(libs.plugins.pivi.android.application)
  alias(libs.plugins.pivi.android.compose)
  alias(libs.plugins.pivi.hilt)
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
  implementation(projects.core.designsystem)
  implementation(libs.androidx.activity.compose)
}
