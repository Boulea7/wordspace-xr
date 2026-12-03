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
            // Robolectric screenshot tests need the merged manifest/resources and
            // the real Android asset pipeline on the unit-test classpath.
            isIncludeAndroidResources = true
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

    // Pure-Kotlin core domain unit tests (junit + real org.json).
    testImplementation(libs.junit)
    testImplementation(libs.org.json)

    // JVM Compose screenshot pipeline for the real store screens
    // (app/src/test/kotlin/.../screenshot/StoreScreenScreenshotTest.kt).
    // Roborazzi hosts the real Compose content in a Robolectric Activity and
    // writes PNGs; nothing here is packaged into the APK.
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}

// Directory the screenshot tests write real-*.png into. The recordStoreScreens
// task points it at store/screens (committed store assets); plain
// testDebugUnitTest runs keep the default under app/build/store-screens so the
// normal unit-test task never mutates tracked store images.
val storeScreensDir: String =
    (project.findProperty("storeScreensDir")?.toString()
        ?: layout.buildDirectory.dir("store-screens").get().asFile.absolutePath)

tasks.withType<Test>().configureEach {
    // Robolectric's interceptors reflect on JDK internals (FileDescriptor etc.)
    // when running on JDK 21; open the modules they touch.
    jvmArgs(
        "--add-opens=java.base/java.io=ALL-UNNAMED",
        "--add-opens=java.base/java.lang=ALL-UNNAMED",
        "--add-opens=java.base/java.util=ALL-UNNAMED",
    )
    // Roborazzi only rasterizes when the task type is Record/Verify; without
    // the Roborazzi Gradle plugin these properties are not set and
    // captureRoboImage() silently no-ops. The screenshot tests always capture
    // (their assertions fail if no PNG is produced).
    systemProperty("roborazzi.test.record", "true")
    if (name == "testDebugUnitTest") {
        systemProperty("store.screens.dir", storeScreensDir)
    }
}

// Convenience entry point: render only the Roborazzi store-screen tests and
// write the PNGs straight into store/screens/. Usage:
//   JAVA_HOME=... ANDROID_HOME=... ./gradlew :app:recordStoreScreens
tasks.register<Test>("recordStoreScreens") {
    group = "store"
    description = "Render the real Compose Today/study/decks/stats screens on the JVM into store/screens/real-*.png."
    val unitTest = tasks.named("testDebugUnitTest").get() as Test
    testClassesDirs = unitTest.testClassesDirs
    classpath = unitTest.classpath
    workingDir = project.projectDir
    useJUnit()
    filter {
        includeTestsMatching("io.github.boulea7.wordspace.screenshot.*")
    }
    systemProperty("store.screens.dir", rootProject.file("store/screens").absolutePath)
    jvmArgs("-Xmx2048m", "-Dfile.encoding=UTF-8")
    testLogging {
        events(org.gradle.api.tasks.testing.logging.TestLogEvent.PASSED,
            org.gradle.api.tasks.testing.logging.TestLogEvent.FAILED,
            org.gradle.api.tasks.testing.logging.TestLogEvent.SKIPPED)
        showStandardStreams = true
    }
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
