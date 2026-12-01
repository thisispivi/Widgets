buildscript {
  dependencies {
    /* AGP's transitive tool dependencies lag their security fixes; these do not enter the APK. */
    constraints {
      add("classpath", libs.build.guava)
      add("classpath", libs.build.bcprov)
      add("classpath", libs.build.bcpkix)
      add("classpath", libs.build.bcutil)
      add("classpath", libs.build.jose4j)
      add("classpath", libs.build.jdom)
      add("classpath", libs.build.commons.lang)
      add("classpath", libs.build.httpclient)
    }
  }
}

plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.android.library) apply false
  alias(libs.plugins.compose) apply false
  alias(libs.plugins.hilt) apply false
  alias(libs.plugins.kotlin.jvm) apply false
  alias(libs.plugins.kotlin.serialization) apply false
  alias(libs.plugins.ksp) apply false
  alias(libs.plugins.pivi.spotless)
}

/* Points git at the committed hooks so a fresh clone runs them without a manual step. */
tasks.register<Exec>("installGitHooks") {
  commandLine("git", "config", "core.hooksPath", ".githooks")
}
