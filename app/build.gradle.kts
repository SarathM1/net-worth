import java.util.Base64

// AGP 9 has built-in Kotlin support, so no separate kotlin-android plugin is needed.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// ── Release signing (ADR 0004) ───────────────────────────────────────────────────────────────
// Secrets live in `pass`, never in the repo or gradle.properties. They are read only when a release
// APK is actually being packaged, so debug builds and tests never touch `pass` (or its passphrase).
val releaseSigningRequested = gradle.startParameter.taskNames.any {
    Regex("""(^|:)(assemble|install|package|bundle)Release$""").containsMatchIn(it)
}
if (releaseSigningRequested && gradle.startParameter.isConfigurationCacheRequested) {
    throw GradleException(
        "Release signing reads secrets from `pass`; run it without the configuration cache so they are " +
            "never written to Gradle's cache on disk: ./gradlew installRelease --no-configuration-cache " +
            "(or scripts/install-release.sh)."
    )
}
fun pass(entry: String): String =
    providers.exec { commandLine("pass", "show", entry) }.standardOutput.asText.get().trim()
val releaseKeystore = layout.buildDirectory.file("signing/release.jks").get().asFile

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

    signingConfigs {
        if (releaseSigningRequested) create("release") {
            releaseKeystore.parentFile.mkdirs()
            releaseKeystore.writeBytes(Base64.getMimeDecoder().decode(pass("networth/release-keystore/jks")))
            storeFile = releaseKeystore
            storePassword = pass("networth/release-keystore/store-password")
            keyAlias = "networth"
            keyPassword = pass("networth/release-keystore/key-password")
        }
    }

    buildTypes {
        debug {
            // Installs beside the release build; uses its own Sheet (ADR 0004).
            applicationIdSuffix = ".debug"
        }
        release {
            if (releaseSigningRequested) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures { compose = true }

    // Robolectric: the ledger is tested on the JVM against an in-memory Room database.
    testOptions { unitTests { isIncludeAndroidResources = true } }
}

// Exported schemas are committed so every database change has a reviewable, testable migration.
room { schemaDirectory("$projectDir/schemas") }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime)
    implementation(libs.play.services.auth)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.kotlinx.coroutines.test)
}

// Don't leave the decoded keystore on disk after packaging.
tasks.matching { it.name == "packageRelease" }.configureEach {
    doLast { releaseKeystore.delete() }
}
