import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/** Hilt with its compiler on KSP, for the app and every module that contributes bindings. */
public class HiltConventionPlugin : Plugin<Project> {
  override fun apply(target: Project): Unit =
    with(target) {
      pluginManager.apply("com.google.devtools.ksp")
      pluginManager.apply("com.google.dagger.hilt.android")
      dependencies {
        add("implementation", libs.findLibrary("hilt-android").get())
        add("ksp", libs.findLibrary("hilt-compiler").get())
      }
    }
}
