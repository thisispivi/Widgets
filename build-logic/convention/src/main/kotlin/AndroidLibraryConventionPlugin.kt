import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** An Android library module: every `core` module that needs the framework, and every feature. */
public class AndroidLibraryConventionPlugin : Plugin<Project> {
  override fun apply(target: Project): Unit =
    with(target) {
      pluginManager.apply("com.android.library")
      pluginManager.apply("pivi.detekt")
      pluginManager.apply("pivi.spotless")
      extensions.configure<LibraryExtension> { configureAndroid(this) }
    }
}
