import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** The Android app module: shared Android setup plus the target SDK, which only an app declares. */
public class AndroidApplicationConventionPlugin : Plugin<Project> {
  override fun apply(target: Project): Unit =
    with(target) {
      pluginManager.apply("com.android.application")
      pluginManager.apply("pivi.detekt")
      pluginManager.apply("pivi.spotless")
      extensions.configure<ApplicationExtension> {
        configureAndroid(this)
        defaultConfig.targetSdk = 37
        /* The app's lint run also covers the modules it depends on, so findings are not split. */
        lint.checkDependencies = true
      }
    }
}
