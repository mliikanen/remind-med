plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.ktlint)
}

// Our own checks for Android Lint, which runs them on the app. Nothing of this is in the app.
dependencies {
    compileOnly(libs.lint.api)
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.lint.api)
    testImplementation(libs.lint.tests)
}
