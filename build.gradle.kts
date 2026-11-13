plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.android.library) apply false
  alias(libs.plugins.compose) apply false
  alias(libs.plugins.hilt) apply false
  alias(libs.plugins.kotlin.jvm) apply false
  alias(libs.plugins.kotlin.serialization) apply false
  alias(libs.plugins.ksp) apply false
  alias(libs.plugins.room) apply false
  alias(libs.plugins.pivi.spotless)
}

/* Points git at the committed hooks so a fresh clone runs them without a manual step. */
tasks.register<Exec>("installGitHooks") {
  commandLine("git", "config", "core.hooksPath", ".githooks")
}
