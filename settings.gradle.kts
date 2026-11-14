pluginManagement {
  includeBuild("build-logic")
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
}

dependencyResolutionManagement {
  repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
  repositories {
    google()
    mavenCentral()
  }
}

rootProject.name = "PiviWidgets"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(
  ":app",
  ":core:common",
  ":core:datastore",
  ":core:designsystem",
  ":core:model",
  ":core:testing",
  ":feature:calendar",
  ":feature:health",
  ":feature:mail",
  ":feature:smarthome",
  ":feature:weather",
)
