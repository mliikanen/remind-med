plugins {
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.sqldelight) apply false
    alias(libs.plugins.firebaseAppDistribution) apply false
    alias(libs.plugins.googleServices) apply false
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}

allprojects {
    pluginManager.withPlugin("org.jlleitschuh.gradle.ktlint") {
        configure<org.jlleitschuh.gradle.ktlint.KtlintExtension> {
            version.set(rootProject.libs.versions.ktlint.get())
            filter { exclude { it.file.path.contains("${java.io.File.separator}build${java.io.File.separator}") } }
        }
    }
    // A Kotlin compiler warning fails the build, so none can pile up.
    tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach {
        compilerOptions.allWarningsAsErrors.set(true)
    }
}

detekt {
    source.setFrom(
        subprojects.map { it.layout.projectDirectory.dir("src") } +
            fileTree(rootDir) { include("*.gradle.kts", "*/*.gradle.kts") },
    )
    basePath.set(rootDir)
    buildUponDefaultConfig.set(true)
    config.setFrom(file("config/detekt/detekt.yml"))
}

tasks.register("codeQuality") {
    group = "verification"
    description = "Runs ktlint, detekt and Android lint (both app flavors), with our own lint checks and their tests, and compares the apps' library versions."
    dependsOn(":ktlintCheck", ":androidApp:ktlintCheck", ":noteparser:ktlintCheck", ":lint:ktlintCheck", ":lint:test", "detekt")
    dependsOn(":androidApp:lintFakeDebug", ":androidApp:lintProductionDebug")
    dependsOn(":androidApp:checkSameVersions")
}
