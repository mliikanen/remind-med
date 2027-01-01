plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.sqldelight)
    alias(libs.plugins.ktlint)
}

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
        versionCode = 1
        versionName = "0.1.0"
    }

    buildFeatures { compose = true }

    // `production` is the real app. `fake` is what Maestro installs: it alone contains the test controls (TestControls).
    flavorDimensions += "environment"
    productFlavors {
        create("production") { dimension = "environment" }
        create("fake") { dimension = "environment" }
    }

    lint {
        warningsAsErrors = true
        abortOnError = true
        // These compare with what is published online, so they would fail without a code change.
        disable += setOf("NewerVersionAvailable", "GradleDependency", "AndroidGradlePluginVersion", "OldTargetApi")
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
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.sqldelight.android.driver)
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.sqldelight.sqlite.driver)
}
