import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/**
 * A `feature` module: an Android library with Compose and Hilt that may depend on `core` and never
 * on another feature. Declaring the `core` dependencies here keeps that rule in one place instead
 * of five build files; a feature build file that adds `project(":feature:…")` is the violation to
 * look for in review.
 */
public class AndroidFeatureConventionPlugin : Plugin<Project> {
  override fun apply(target: Project): Unit =
    with(target) {
      pluginManager.apply("pivi.android.library")
      pluginManager.apply("pivi.android.compose")
      pluginManager.apply("pivi.hilt")
      dependencies {
        add("implementation", project(":core:common"))
        add("implementation", project(":core:designsystem"))
        add("implementation", project(":core:model"))
        add("testImplementation", project(":core:testing"))
      }
    }
}
