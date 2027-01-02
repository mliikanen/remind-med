import org.gradle.api.tasks.options.Option
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.ktlint)
}

// What the app's module compiles to. `release` keeps out what Java has added since, which Android may not have.
java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

// The evals use what the app uses, but are never part of it.
val eval: SourceSet = sourceSets.create("eval")

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
        freeCompilerArgs.add("-Xjdk-release=11")
    }
    target.compilations.getByName("eval").associateWith(target.compilations.getByName("main"))
    target.compilations.getByName("test").associateWith(target.compilations.getByName("eval"))
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

tasks.test {
    // The saved results of the engines are checked too.
    inputs.dir("evals")
}

/** Measures how well an engine reads instructions (docs/adding-an-engine.md). It calls the real engine, which costs money. */
abstract class Eval : JavaExec() {
    @get:Input
    @get:Optional
    @set:Option(option = "engine", description = "The ID of the engine")
    var engine: String? = null

    @get:Input
    @get:Optional
    @set:Option(option = "model", description = "Other models to compare, separated by commas")
    var model: String? = null

    @get:Input
    @get:Optional
    @set:Option(option = "cases", description = "A folder with your own cases.json, which is only shown and never saved")
    var cases: String? = null

    @get:Input
    @get:Optional
    @set:Option(option = "runs", description = "How many times each note is read, if not 3. Fewer can't be saved")
    var runs: String? = null

    @get:Input
    @get:Optional
    @set:Option(option = "at-once", description = "How many notes are read at once, for plans with a low rate limit")
    var atOnce: String? = null

    @get:Input
    @get:Optional
    @set:Option(option = "replies", description = "A file with replies that were collected on a phone, instead of asking the engine")
    var replies: String? = null

    @get:Input
    @set:Option(option = "save", description = "Saves the results, which an engine needs before the app offers it")
    var save: Boolean = false

    override fun exec() {
        val options = mapOf("engine" to engine, "model" to model, "cases" to cases, "runs" to runs, "at-once" to atOnce, "replies" to replies)
        args(options.mapNotNull { (name, value) -> value?.let { "--$name=$it" } } + listOfNotNull("--save".takeIf { save }))
        super.exec()
    }
}

tasks.register<Eval>("eval") {
    group = "verification"
    description = "Measures how well an engine reads instructions. Calls the real engine, with your key."
    mainClass.set("com.mikonoma.noteparser.EvalKt")
    classpath = eval.runtimeClasspath
    workingDir = projectDir
}
