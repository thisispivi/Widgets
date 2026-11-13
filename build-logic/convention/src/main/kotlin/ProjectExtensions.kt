import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension

/** The version catalog, which convention plugins cannot reach through the generated accessor. */
internal val Project.libs: VersionCatalog
  get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

/**
 * SDK levels and checks shared by every Android module. minSdk 33 is the floor that gives
 * `USE_EXACT_ALARM`, dynamic color and the Android 12+ widget APIs without compatibility branches;
 * the app targets one modern Samsung phone, so nothing older is worth the code.
 */
internal fun Project.configureAndroid(extension: CommonExtension) {
  extension.apply {
    compileSdk = 37
    defaultConfig.minSdk = 33
    compileOptions.sourceCompatibility = JavaVersion.VERSION_21
    compileOptions.targetCompatibility = JavaVersion.VERSION_21
    lint.warningsAsErrors = true
    lint.abortOnError = true
    /*
     * Fires on lint jars that AndroidX ships against an older lint API (lifecycle's today). Lint
     * already skips those checks; failing the build would only block on a library release.
     */
    lint.disable += "ObsoleteLintCustomCheck"
  }
  configureKotlin()
}

/**
 * Explicit API mode makes every module state its public surface, which the module rules rely on.
 */
internal fun Project.configureKotlin() {
  extensions.getByType<KotlinProjectExtension>().explicitApi()
}
