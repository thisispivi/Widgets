plugins { `kotlin-dsl` }

group = "dev.pivi.widgets.buildlogic"

dependencies {
  /* The same patched toolchain as the consuming build, including AGP's compile-only graph. */
  constraints {
    add("compileOnly", libs.build.guava)
    add("compileOnly", libs.build.bcprov)
    add("compileOnly", libs.build.bcpkix)
    add("compileOnly", libs.build.bcutil)
    add("compileOnly", libs.build.jose4j)
    add("compileOnly", libs.build.jdom)
    add("compileOnly", libs.build.commons.lang)
    add("compileOnly", libs.build.httpclient)
  }
  compileOnly(libs.android.gradlePlugin)
  compileOnly(libs.compose.gradlePlugin)
  compileOnly(libs.kotlin.gradlePlugin)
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
    register("spotless") {
      id = "pivi.spotless"
      implementationClass = "SpotlessConventionPlugin"
    }
  }
}
