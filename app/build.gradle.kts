plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "io.github.boulea7.wordspace"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.boulea7.wordspace"
        minSdk = 35
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        ndk { abiFilters.add("arm64-v8a") }
        androidResources { noCompress += listOf(".bundle", ".glb", ".ktx", ".usdz") }
    }

    // Keep native arm64-v8a .so libraries uncompressed and 16 KB ELF page-aligned (Android 16 & Vibe Lab).
    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            // Core domain tests run on the JVM; org.json real artifact is added as
            // testImplementation so Android's stub org.json does not throw.
            isReturnDefaultValues = true
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.appcompat)
    implementation(platform(libs.spatial.bom))
    implementation(libs.spatial.core)
    implementation(libs.spatial.foundation)
    implementation(libs.spatial.ui.platform)
    implementation(libs.spatial.ui.foundation)
    implementation(libs.spatial.ui.design)
    implementation(libs.spatial.ui.sense)
    implementation(libs.spatial.ui.tracking)

    // Pure-Kotlin core domain unit tests (junit + real org.json; both already in the
    // offline Gradle cache; no new network dependencies).
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}

// Required by PICO Spatial BOM so upstream Compose UI artifacts do not collide with Spatial UI.
configurations.all {
    resolutionStrategy {
        exclude("androidx.compose.ui", "ui")
        exclude("androidx.compose.ui", "ui-graphics")
        exclude("androidx.compose.ui", "ui-text")
        exclude("androidx.compose.foundation", "foundation")
    }
}
