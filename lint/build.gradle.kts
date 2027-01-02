plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.ktlint)
}

// Android Lint's own version is always that of AGP plus 23: 32.5.3 for 9.5.3.
val agp = libs.versions.agp.get()
val lintVersion = "${agp.substringBefore('.').toInt() + 23}.${agp.substringAfter('.')}"

// Our own checks for Android Lint, which runs them on the app. Nothing of this is in the app.
dependencies {
    compileOnly("com.android.tools.lint:lint-api:$lintVersion")
    testImplementation(libs.kotlin.test.junit)
    testImplementation("com.android.tools.lint:lint-api:$lintVersion")
    testImplementation("com.android.tools.lint:lint-tests:$lintVersion")
}
