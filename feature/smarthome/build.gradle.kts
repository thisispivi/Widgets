plugins {
  alias(libs.plugins.pivi.android.feature)
  alias(libs.plugins.kotlin.serialization)
}

/*
 * The Home APIs SDK is not on a public repository. With it in third_party/home-apis the real
 * client compiles from src/homeApis; without it, src/noHomeApis reports "SDK missing", so the
 * build (and CI) stays green and onboarding says what to do.
 */
val homeApisSdk =
  rootProject.file("third_party/home-apis/com/google/android/gms/play-services-home").exists()

android { namespace = "dev.pivi.widgets.feature.smarthome" }

/* The variant API, not sourceSets: KSP (and so Hilt) reads its sources from here. */
androidComponents.onVariants { variant ->
  variant.sources.kotlin?.addStaticSourceDirectory(
    layout.projectDirectory
      .dir(if (homeApisSdk) "src/homeApis/kotlin" else "src/noHomeApis/kotlin")
      .asFile
      .path
  )
}

dependencies {
  implementation(libs.kotlinx.serialization.json)
  if (homeApisSdk) {
    implementation(libs.play.services.home)
    implementation(libs.play.services.home.types)
  }
}
