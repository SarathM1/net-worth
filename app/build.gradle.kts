// AGP 9 has built-in Kotlin support, so no separate kotlin-android plugin is needed.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.sarathm1.networth"
    // Android 17 (API 37.2) — matches the Vivo X300 FE. AndroidX/Compose libs require >= 37.1.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.sarathm1.networth"
        minSdk = 31          // Android 12+; raise/lower deliberately
        targetSdk = 37       // Android 17
        versionCode = 1
        versionName = "0.1.0"

        // Snapdragon 8 Gen 5 is 64-bit only: ship just arm64-v8a native code (if any is ever added).
        ndk { abiFilters += "arm64-v8a" }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures { compose = true }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.play.services.auth) // SPIKE (spike/drive-file branch only)
}
