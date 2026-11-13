import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.configure

/** A pure Kotlin module, used by `core/model` so the domain types cannot reach for Android. */
public class JvmLibraryConventionPlugin : Plugin<Project> {
  override fun apply(target: Project): Unit =
    with(target) {
      pluginManager.apply("org.jetbrains.kotlin.jvm")
      pluginManager.apply("pivi.detekt")
      pluginManager.apply("pivi.spotless")
      extensions.configure<JavaPluginExtension> {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
      }
      configureKotlin()
    }
}
