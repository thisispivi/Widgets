plugins {
  alias(libs.plugins.pivi.android.feature)
  alias(libs.plugins.kotlin.serialization)
}

/*
 * The Samsung Health Data SDK is a manual download (docs/GUIDE.md, Health) kept out of git. With
 * its .aar in third_party/samsung-health the real source compiles from src/samsungHealth; without
 * it, src/noSamsungHealth reports "SDK missing", so the build (and CI) stays green. The library
 * compiles against the .aar and the app packages it: a library cannot bundle a local .aar.
 */
val samsungHealthSdk =
  rootProject.file("third_party/samsung-health").listFiles { it.extension == "aar" }?.firstOrNull()

android { namespace = "dev.pivi.widgets.feature.health" }

/* The variant API, not sourceSets: KSP (and so Hilt) reads its sources from here. */
androidComponents.onVariants { variant ->
  variant.sources.kotlin?.addStaticSourceDirectory(
    layout.projectDirectory
      .dir(
        if (samsungHealthSdk != null) "src/samsungHealth/kotlin" else "src/noSamsungHealth/kotlin"
      )
      .asFile
      .path
  )
}

dependencies {
  implementation(libs.androidx.health.connect)
  implementation(libs.kotlinx.serialization.json)
  if (samsungHealthSdk != null) compileOnly(files(samsungHealthSdk))
  constraints {
    /* Health Connect's client pulls Guava 32.0.0, open to GHSA-xxph-c9ww-hj94; fixed from 33.7.2. */
    implementation(libs.guava) { because("GHSA-xxph-c9ww-hj94 in the Guava Health Connect pulls") }
  }
}
