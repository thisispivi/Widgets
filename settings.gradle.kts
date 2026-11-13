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
    /* The Google Home APIs SDK is a manual download (docs/SETUP-HOME-APIS.md); empty otherwise. */
    maven {
      url = uri("third_party/home-apis")
      content {
        includeModule("com.google.android.gms", "play-services-home")
        includeModule("com.google.android.gms", "play-services-home-types")
      }
    }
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
  ":feature:alarms",
  ":feature:calendar",
  ":feature:health",
  ":feature:smarthome",
  ":feature:weather",
)
