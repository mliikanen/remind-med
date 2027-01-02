import com.android.build.api.artifact.ScopedArtifact
import com.android.build.api.variant.ScopedArtifacts
import com.github.takahirom.roborazzi.AnnotationFilter
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.google.firebase.appdistribution.gradle.firebaseAppDistribution
import java.util.Properties
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.sqldelight)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.roborazzi)
    alias(libs.plugins.firebaseAppDistribution)
    alias(libs.plugins.googleServices)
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

    testOptions.unitTests {
        isIncludeAndroidResources = true
        // Shadows and rounded corners in screenshots as on a phone.
        all { it.systemProperty("robolectric.pixelCopyRenderMode", "hardware") }
    }

    // `production` is the real app. `fake` is what Maestro installs: it alone contains the test controls (TestControls).
    flavorDimensions += "environment"
    productFlavors {
        create("production") { dimension = "environment" }
        create("fake") {
            dimension = "environment"
            applicationIdSuffix = ".fake"
            // Its release runs on the emulator too.
            ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        }
    }
    // With the flavor's suffix, every kind of app can be installed beside the released one and never touches its data.
    buildTypes.getByName("debug") { applicationIdSuffix = ".debug" }

    // The library that reads labels is several megabytes for each kind of processor. All Pixels that can run the app have the first one,
    // and the emulator on a computer has the other.
    buildTypes.getByName("release") { ndk { abiFilters += "arm64-v8a" } }
    buildTypes.getByName("debug") { ndk { abiFilters += listOf("arm64-v8a", "x86_64") } }

    // R8 leaves out what isn't used and renames the rest. Unit tests run on code that it hasn't touched, but Maestro's flows on the fake
    // release. `-PshrinkDebug` makes the real app in the same way without the release's key, to try on a phone (docs/pixel-checklist.md).
    val shrunk = listOfNotNull("release", "debug".takeIf { providers.gradleProperty("shrinkDebug").isPresent })
    shrunk.map(buildTypes::getByName).forEach {
        it.isDebuggable = false
        it.isMinifyEnabled = true
        it.isShrinkResources = true
        it.proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
    }

    lint {
        warningsAsErrors = true
        abortOnError = true
        // These compare with what is published online, so they would fail without a code change.
        disable += setOf("NewerVersionAvailable", "GradleDependency", "AndroidGradlePluginVersion", "OldTargetApi")
        // The app is for phones.
        disable += "ChromeOsAbiSupport"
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
    tasks.matching { it.name.matches(Regex("packageProductionRelease(Bundle)?")) }.configureEach { dependsOn(checkReleaseSigning) }
}

/** Fails if a release would contain Kide's debug server (docs/debugging.md), what lets any app pass App Check, or the page for evals. */
abstract class CheckReleaseContents : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val jars: ListProperty<RegularFile>

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val directories: ListProperty<Directory>

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val classes = jars.get().flatMap { jar -> ZipFile(jar.asFile).use { zip -> zip.entries().asSequence().map { it.name }.toList() } } +
            directories.get().flatMap { directory -> directory.asFileTree.files.map { it.relativeTo(directory.asFile).invariantSeparatorsPath } }
        // Otherwise this looked in the wrong place.
        check(classes.any { it == "org/fuusio/kide/presentation/PresentationProcessor.class" }) { "Kide itself isn't in the release." }
        val found = classes.filter { name -> DEBUG_ONLY.any(name::startsWith) }
        if (found.isNotEmpty()) throw GradleException("The release contains debug tools, such as ${found.first()}.")
        report.get().asFile.writeText("${classes.size} classes and files checked\n")
    }

    private companion object {
        val DEBUG_ONLY = listOf("org/fuusio/kide/devtools/", "com/google/firebase/appcheck/debug/", "com/mikonoma/remindmed/evals/")
    }
}

/**
 * Fails if a library has different versions in different kinds of app, or in their unit tests. Gradle chooses them for each kind by itself,
 * so without this the tests could run on other versions than the release has. A library that only some of them have is fine.
 */
abstract class CheckSameVersions : DefaultTask() {
    /** For each kind of app, its libraries and their versions. */
    @get:Input
    abstract val versions: MapProperty<String, Map<String, String>>

    @TaskAction
    fun check() {
        val kinds = versions.get()
        val libraries = kinds.values.flatMap { it.keys }.toSortedSet()
        val different = libraries.associateWith { library ->
            kinds.keys.filter { library in kinds.getValue(it) }.groupBy { kinds.getValue(it).getValue(library) }
        }
            .filterValues { it.size > 1 }
            .map { (library, byVersion) -> "$library: " + byVersion.entries.joinToString { (version, names) -> "$version in ${names.joinToString(" and ")}" } }
        if (different.isNotEmpty()) throw GradleException("Libraries with different versions:\n" + different.joinToString("\n"))
    }
}

// The fake app and the unit tests follow the real app, also when a library is only in the real one but brings a newer version of something
// in both.
listOf("Debug", "Release").forEach { buildType ->
    val real = "production${buildType}RuntimeClasspath"
    val followers = setOf("fake${buildType}RuntimeClasspath", "fake${buildType}UnitTestRuntimeClasspath", "production${buildType}UnitTestRuntimeClasspath")
    configurations.matching { it.name in followers }.configureEach { shouldResolveConsistentlyWith(configurations.getByName(real)) }
}

val checkSameVersions = tasks.register<CheckSameVersions>("checkSameVersions") {
    group = "verification"
    description = "Checks that every kind of app has the same versions of its libraries."
}

androidComponents {
    // It is never distributed, so anyone can build it, as CI does.
    onVariants(selector().withFlavor("environment" to "fake").withBuildType("release")) { variant ->
        variant.signingConfig.from(android.signingConfigs.getByName("debug"))
    }
    onVariants { variant ->
        (listOf(variant) + variant.nestedComponents).forEach { kind ->
            val libraries = kind.runtimeConfiguration.incoming.resolutionResult.rootComponent.map { root ->
                val found = mutableMapOf<String, String>()
                val seen = mutableSetOf(root)
                val waiting = ArrayDeque(listOf(root))
                while (waiting.isNotEmpty()) {
                    val component = waiting.removeFirst()
                    (component.id as? ModuleComponentIdentifier)?.let { found["${it.group}:${it.module}"] = it.version }
                    component.dependencies.filterIsInstance<ResolvedDependencyResult>().map { it.selected }.filterTo(waiting, seen::add)
                }
                found.toMap()
            }
            checkSameVersions.configure { versions.put(kind.name, libraries) }
        }
    }
    onVariants(selector().withBuildType("release")) { variant ->
        val name = variant.name.replaceFirstChar(Char::uppercase)
        val check = tasks.register<CheckReleaseContents>("check${name}Contents") {
            report.set(layout.buildDirectory.file("reports/release-contents/${variant.name}.txt"))
        }
        variant.artifacts.forScope(ScopedArtifacts.Scope.ALL).use(check)
            .toGet(ScopedArtifact.CLASSES, CheckReleaseContents::jars, CheckReleaseContents::directories)
        // So that no release is ever built without it.
        tasks.matching { it.name in setOf("package$name", "package${name}Bundle") }.configureEach { dependsOn(check) }
    }
}

// Every preview annotated with ScreenshotTest is a test, which compares it with its picture in src/testFake/screenshots.
roborazzi {
    outputDir = layout.projectDirectory.dir("src/testFake/screenshots")
    @OptIn(ExperimentalRoborazziApi::class)
    generateComposePreviewRobolectricTests {
        enable = true
        packages = listOf("com.mikonoma.remindmed.previews")
        annotationFilter = AnnotationFilter.Include("com.mikonoma.remindmed.previews.ScreenshotTest")
        robolectricConfig = mapOf("sdk" to "[36]", "qualifiers" to "\"w411dp-h914dp-xhdpi\"")
    }
}

// Two stores, split by sensitivity (design decision 7).
// The fake app has no account of its own in Firebase, and no google-services.json.
tasks.matching { it.name.startsWith("processFake") && it.name.endsWith("GoogleServices") }.configureEach { enabled = false }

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
    implementation(projects.noteparser)
    lintChecks(projects.lint)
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
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.mlkit.text)
    implementation(libs.androidx.work)
    // The real app has it from Firebase, and in it a class of WorkManager's that is otherwise in a small library of its own.
    "fakeRuntimeOnly"(libs.guava)
    "productionImplementation"(platform(libs.firebase.bom))
    "productionImplementation"(libs.firebase.ai)
    "productionImplementation"(libs.firebase.appcheck.playintegrity)
    "productionImplementation"(libs.firebase.auth)
    "productionImplementation"(libs.firebase.firestore)
    "productionImplementation"(libs.androidx.credentials)
    "productionImplementation"(libs.androidx.credentials.play)
    "productionImplementation"(libs.googleid)
    "productionImplementation"(libs.mlkit.genai.prompt)
    "productionImplementation"(libs.kotlinx.coroutines.play)
    implementation(libs.sqldelight.android.driver)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.junit)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.previews)
    testImplementation(libs.composable.preview.scanner)
    testImplementation(libs.kide.test)
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.sqldelight.sqlite.driver)
}
