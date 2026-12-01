import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension

/** The version catalog, which convention plugins cannot reach through the generated accessor. */
internal val Project.libs: VersionCatalog
  get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

/**
 * SDK levels and checks shared by every Android module. minSdk 33 is the floor that gives dynamic
 * color and the Android 12+ widget APIs without compatibility branches; the app targets one modern
 * Samsung phone, so nothing older is worth the code.
 */
internal fun Project.configureAndroid(extension: CommonExtension) {
  extension.apply {
    compileSdk = 37
    defaultConfig.minSdk = 33
    compileOptions.sourceCompatibility = JavaVersion.VERSION_21
    compileOptions.targetCompatibility = JavaVersion.VERSION_21
    /* Robolectric tests render sections that read string resources. */
    testOptions.unitTests.isIncludeAndroidResources = true
    testOptions.unitTests.all {
      /* Robolectric's SDK 36 runtime reaches into this JDK package; the JDK closes it by default. */
      it.jvmArgs("--add-opens=java.base/jdk.internal.access=ALL-UNNAMED")
      /*
       * Hilt generates unit-test sources in every module it is applied to, so a module without
       * tests of its own would fail Gradle's "no tests discovered" guard for a reason that is not a
       * misconfiguration.
       */
      it.failOnNoDiscoveredTests.set(false)
    }
    lint.warningsAsErrors = true
    lint.abortOnError = true
    /*
     * Fires on lint jars that AndroidX ships against an older lint API (lifecycle's today). Lint
     * already skips those checks; failing the build would only block on a library release.
     */
    lint.disable += "ObsoleteLintCustomCheck"
    /*
     * Asks Maven Central at build time, so any library release turns a green commit red. Dependabot
     * proposes the updates instead.
     */
    lint.disable += setOf("NewerVersionAvailable", "GradleDependency", "AndroidGradlePluginVersion")
  }
  /* Lint and annotation processors resolve outside the plugin classpath, with the same old jars. */
  val buildSecurity =
    configurations.create("buildSecurity") {
      isCanBeConsumed = false
      isCanBeResolved = false
    }
  dependencies {
    constraints {
      add(buildSecurity.name, libs.findLibrary("build-guava").get())
      add(buildSecurity.name, libs.findLibrary("build-bcprov").get())
      add(buildSecurity.name, libs.findLibrary("build-bcpkix").get())
      add(buildSecurity.name, libs.findLibrary("build-bcutil").get())
      add(buildSecurity.name, libs.findLibrary("build-jose4j").get())
      add(buildSecurity.name, libs.findLibrary("build-jdom").get())
      add(buildSecurity.name, libs.findLibrary("build-commons-lang").get())
      add(buildSecurity.name, libs.findLibrary("build-httpclient").get())
    }
  }
  configurations.configureEach {
    if (
      name == "androidLintTool" ||
        name.startsWith("hiltAnnotationProcessor") ||
        name.contains("ksp", ignoreCase = true)
    ) {
      extendsFrom(buildSecurity)
    }
  }
  configureKotlin()
}

/**
 * Explicit API mode makes every module state its public surface, which the module rules rely on.
 */
internal fun Project.configureKotlin() {
  extensions.getByType<KotlinProjectExtension>().explicitApi()
}
