import com.android.build.api.artifact.ScopedArtifact
import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ScopedArtifacts
import com.google.firebase.appdistribution.gradle.firebaseAppDistribution
import java.util.Properties
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.sqldelight)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.firebaseAppDistribution)
}

// The version comes from git and is never edited by hand: the number of commits, and the commit itself.
val gitCommitCount = providers.exec { commandLine("git", "rev-list", "--count", "HEAD") }.standardOutput.asText.get().trim().toInt()
val gitShortSha = providers.exec { commandLine("git", "rev-parse", "--short", "HEAD") }.standardOutput.asText.get().trim()

android {
    namespace = "com.mikonoma.remindmed"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "com.mikonoma.remindmed"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = gitCommitCount
        versionName = "$gitCommitCount-$gitShortSha"
    }

    buildFeatures { compose = true }

    // `production` is the real app. `fake` is what Maestro installs: it alone contains the test controls (TestControls).
    flavorDimensions += "environment"
    productFlavors {
        create("production") { dimension = "environment" }
        create("fake") {
            dimension = "environment"
            applicationIdSuffix = ".fake"
        }
    }
    // With the flavor's suffix, every kind of app can be installed beside the released one and never touches its data.
    buildTypes.getByName("debug") { applicationIdSuffix = ".debug" }

    lint {
        warningsAsErrors = true
        abortOnError = true
        // These compare with what is published online, so they would fail without a code change.
        disable += setOf("NewerVersionAvailable", "GradleDependency", "AndroidGradlePluginVersion", "OldTargetApi")
    }
}

// A block, so that the configuration cache stores the values and not the script.
run {
    // The signing key and its properties stay outside the repository (docs/distribution.md).
    val keystorePropertiesFile = File(System.getProperty("user.home"), ".android-keystores/remind-med.properties")
    val isSigningConfigured = keystorePropertiesFile.exists()

    android {
        if (isSigningConfigured) {
            val keystore = Properties().apply { keystorePropertiesFile.inputStream().use(::load) }
            val releaseSigning = signingConfigs.create("release") {
                storeFile = file(keystore.getProperty("storeFile"))
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            }
            buildTypes.getByName("release") { signingConfig = releaseSigning }
        }
        // Only the real app is distributed. The notes have no default: whoever uploads must supply them.
        productFlavors.getByName("production") {
            firebaseAppDistribution {
                appId = project.property("firebaseAppId") as String
                groups = project.property("firebaseTesterGroup") as String
                releaseNotesFile = project.findProperty("distributionReleaseNotesFile") as String? ?: ""
            }
        }
    }

    // The tasks that write a release depend on this, so that an unsigned one is never built.
    val keystorePropertiesPath = keystorePropertiesFile.path
    val checkReleaseSigning = tasks.register("checkReleaseSigning") {
        doLast {
            if (!isSigningConfigured) throw GradleException("Missing $keystorePropertiesPath: release signing is not configured. See docs/distribution.md.")
        }
    }
    tasks.matching { it.name.matches(Regex("package(Production|Fake)Release(Bundle)?")) }.configureEach { dependsOn(checkReleaseSigning) }
}

/** Fails if a release would contain Kide's debug server, or the network permission that only the server needs (docs/debugging.md). */
abstract class CheckReleaseContents : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val jars: ListProperty<RegularFile>

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val directories: ListProperty<Directory>

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val manifest: RegularFileProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val classes = jars.get().flatMap { jar -> ZipFile(jar.asFile).use { zip -> zip.entries().asSequence().map { it.name }.toList() } } +
            directories.get().flatMap { directory -> directory.asFileTree.files.map { it.relativeTo(directory.asFile).invariantSeparatorsPath } }
        // Otherwise this looked in the wrong place.
        check(classes.any { it == "org/fuusio/kide/presentation/PresentationProcessor.class" }) { "Kide itself isn't in the release." }
        val found = classes.filter { it.startsWith("org/fuusio/kide/devtools/") }
        if (found.isNotEmpty()) throw GradleException("The release contains Kide's debug tools, such as ${found.first()}.")
        if ("android.permission.INTERNET" in manifest.get().asFile.readText()) throw GradleException("The release has the network permission.")
        report.get().asFile.writeText("${classes.size} classes and files checked\n")
    }
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        val name = variant.name.replaceFirstChar(Char::uppercase)
        val check = tasks.register<CheckReleaseContents>("check${name}Contents") {
            manifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
            report.set(layout.buildDirectory.file("reports/release-contents/${variant.name}.txt"))
        }
        variant.artifacts.forScope(ScopedArtifacts.Scope.ALL).use(check)
            .toGet(ScopedArtifact.CLASSES, CheckReleaseContents::jars, CheckReleaseContents::directories)
        // So that no release is ever built without it.
        tasks.matching { it.name in setOf("package$name", "package${name}Bundle") }.configureEach { dependsOn(check) }
    }
}

// Two stores, split by sensitivity (design decision 7).
sqldelight {
    databases {
        create("AlarmDatabase") {
            packageName.set("com.mikonoma.remindmed.store.alarm")
            srcDirs("src/main/sqldelight/alarm")
        }
        create("MedDatabase") {
            packageName.set("com.mikonoma.remindmed.store.med")
            srcDirs("src/main/sqldelight/med")
        }
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.kide)
    implementation(libs.kide.navigation)
    // Lets a computer read and control the running app, so it must never be in a release (CheckReleaseContents).
    debugImplementation(libs.kide.devtools)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.sqldelight.android.driver)
    testImplementation(libs.kide.test)
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.kotlinx.serialization.json)
    testImplementation(libs.sqldelight.sqlite.driver)
}
