import com.diffplug.gradle.spotless.SpotlessExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * ktfmt (Google style) for Kotlin sources and build scripts. The root project also formats
 * `build-logic`, which as an included build has no module of its own that runs Spotless.
 */
public class SpotlessConventionPlugin : Plugin<Project> {
  override fun apply(target: Project): Unit =
    with(target) {
      pluginManager.apply("com.diffplug.spotless")
      val ktfmtVersion = libs.findVersion("ktfmt").get().requiredVersion
      val isRoot = this == rootProject
      extensions.configure<SpotlessExtension> {
        kotlin {
          target(if (isRoot) "build-logic/convention/src/**/*.kt" else "src/**/*.kt")
          ktfmt(ktfmtVersion).googleStyle()
        }
        kotlinGradle {
          target(
            if (isRoot) listOf("*.gradle.kts", "build-logic/**/*.gradle.kts") else "*.gradle.kts"
          )
          ktfmt(ktfmtVersion).googleStyle()
        }
      }
    }
}
