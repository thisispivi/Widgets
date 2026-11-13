import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/**
 * A `feature` module: an Android library with Compose, Glance and Hilt that may depend on `core`
 * and never on another feature. Declaring the `core` dependencies here keeps that rule in one place
 * instead of five build files; a feature build file that adds `project(":feature:…")` is the
 * violation to look for in review.
 */
public class AndroidFeatureConventionPlugin : Plugin<Project> {
  override fun apply(target: Project): Unit =
    with(target) {
      pluginManager.apply("pivi.android.library")
      pluginManager.apply("pivi.android.compose")
      pluginManager.apply("pivi.hilt")
      dependencies {
        add("implementation", project(":core:common"))
        add("implementation", project(":core:datastore"))
        add("implementation", project(":core:designsystem"))
        add("implementation", project(":core:model"))
        add("implementation", libs.findLibrary("androidx-activity-compose").get())
        add("implementation", libs.findLibrary("androidx-glance-appwidget").get())
        add("implementation", libs.findLibrary("androidx-hilt-lifecycle-viewmodel-compose").get())
        add("implementation", libs.findLibrary("androidx-lifecycle-runtime-compose").get())
        add("testImplementation", project(":core:testing"))
      }
    }
}
