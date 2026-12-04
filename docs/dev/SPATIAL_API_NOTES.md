# PICO Spatial SDK 6.3.4 — Compose UI Developer Notes (WordSpace)

> Purpose: let later implementers build the WordSpace UI **without browsing PICO docs** and write code that compiles against the offline Gradle cache. Every API below was taken from (a) the starter template copied into this repo, (b) the actual 6.3.4 AARs / PICO-modified Compose artifacts in `~/.gradle/caches/modules-2/files-2.1`, inspected with `unzip -l` and `javap`, and (c) three working on-machine PICO Compose apps (`gazedrop-xr`, `holovoice-xr`, `netsight-mr`, `~/persona`).
>
> **Verification performed while writing these notes:** the template compiles with the prescribed offline command (`:app:compileDebugKotlin` → BUILD SUCCESSFUL); every non-template snippet in this document was additionally compile-checked in-tree as a temporary Kotlin file against the real classpath (the temporary files were deleted afterwards; the repo contains only this new doc). `node …/spatial-lint/cli.mjs --strict .` reports `PASS 0 errors, 0 warnings`.
>
> Template package today: `com.example.spacepro` (source root `app/src/main/kotlin/com/example/spacepro/`). Product package will be renamed to `io.github.boulea7.wordspace` (see §2.4). All snippets use the same imports regardless of package.

---

## 1. Build, toolchain and the single most important dependency fact

### 1.1 The exact build invocation

Run Gradle **only** in this form (offline cache is authoritative; the headset must not be touched — no `adb install/am/screencap`):

```sh
cd ~/Developer/Personal/wordspace-xr && \
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
./gradlew --offline :app:compileDebugKotlin 2>&1 | tail -60
```

Other verified tasks: `:app:assembleDebug` (produces `app/build/outputs/apk/debug/app-debug.apk`), `:app:dependencies --configuration debugCompileClasspath`.

Toolchain (from `gradle/libs.versions.toml`, `app/build.gradle.kts`, `gradle/wrapper/gradle-wrapper.properties`):

- Gradle 8.13 wrapper; AGP `8.13.2`; Kotlin `2.1.20`; JDK 21 to run Gradle; Java source/target compatibility `VERSION_11`.
- `compileSdk = 35`, `minSdk = 35`, `targetSdk = 35` (PICO OS 6 / Android 16); ABI `arm64-v8a` only.
- Compose is enabled with the **Kotlin Compose compiler plugin** (`org.jetbrains.kotlin.plugin.compose` version `2.1.20` in `libs.versions.toml`). There is **no** `composeOptions { kotlinCompilerExtensionVersion }` — do not add one.
- `android.useAndroidX=true`, `android.nonTransitiveRClass=true`.
- Lint (read-only tool, never modify the kit):

```sh
node ~/Developer/Personal/pico-space-pro-kit/tools/spatial-lint/cli.mjs --strict ~/Developer/Personal/wordspace-xr
# spatial-lint v1.0.0 — scanned 12 file(s)
# PASS 0 errors, 0 warnings — PICO OS 6 Cloud Crystal & Spatial Ergonomics checks clean.
```

### 1.2 THE key fact: PICO ships a *forked* Jetpack Compose under `com.pico.spatial.ui` coordinates, keeping `androidx.compose.*` package names

The starter's `app/build.gradle.kts` declares only PICO + androidx core/appcompat/annotation:

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.example.spacepro"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.example.spacepro"
        minSdk = 35
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        ndk { abiFilters.add("arm64-v8a") }
        androidResources { noCompress += listOf(".bundle", ".glb", ".ktx", ".usdz") }
    }
    packaging { jniLibs { useLegacyPackaging = false } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions { jvmTarget = "11" }
    buildFeatures { compose = true }
}

dependencies {
    implementation(libs.androidx.core.ktx)      // androidx.core:core-ktx:1.13.0 (resolves core 1.16.0)
    implementation(libs.androidx.annotation)    // androidx.annotation:annotation:1.7.0 -> 1.9.1
    implementation(libs.androidx.appcompat)     // androidx.appcompat:appcompat:1.6.1
    implementation(platform(libs.spatial.bom))  // com.pico.spatial:bom:6.3.4
    implementation(libs.spatial.core)           // com.pico.spatial.core:core:6.3.4
    implementation(libs.spatial.foundation)     // com.pico.spatial.foundation:foundation:6.3.4  (ECS/runtime)
    implementation(libs.spatial.ui.platform)    // com.pico.spatial.ui:platform:6.3.4
    implementation(libs.spatial.ui.foundation)  // com.pico.spatial.ui:foundation:6.3.4
    implementation(libs.spatial.ui.design)      // com.pico.spatial.ui:design:6.3.4
    implementation(libs.spatial.ui.sense)       // com.pico.spatial.sense:sense:6.3.4
    implementation(libs.spatial.ui.tracking)    // com.pico.spatial.tracking:tracking:6.3.4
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
```

What actually provides the `androidx.compose.*` classes your code imports (verified inside the AARs):

| Excluded upstream aggregate coordinate | Replacement on the classpath (PICO fork, version **2.2.3**, "PICO Modified Compose UI for SpatialUI") | Packages/classes it contains |
| --- | --- | --- |
| `androidx.compose.ui:ui` | `com.pico.spatial.ui:ui-android:2.2.3` (pulled via `com.pico.spatial.ui:ui:2.2.3` ← `com.pico.spatial.ui:platform:6.3.4`) | `androidx.compose.ui.Modifier`, `androidx.compose.ui.platform.LocalContext` / `LocalView`, `androidx.compose.ui.semantics.*`, `androidx.compose.ui.draw.*`, plus PICO additions `com.pico.spatial.ui.platform.*`, `com.pico.spatial.ui.input.pointer.*` |
| `androidx.compose.ui:ui-graphics` | `com.pico.spatial.ui:ui-graphics-android:2.2.3` | `androidx.compose.ui.graphics.*` (`Color`, `Brush`, `ImageVector`, …) |
| `androidx.compose.ui:ui-text` | `com.pico.spatial.ui:ui-text-android:2.2.3` | `androidx.compose.ui.text.*` (`TextStyle`, `FontWeight`, `TextUnit`, …) |
| `androidx.compose.foundation:foundation` | `com.pico.spatial.ui.foundation:foundation-android:2.2.3` (via `com.pico.spatial.ui.foundation:foundation:6.3.4`) | 1854 `androidx.compose.foundation.*` classes: `background`, `border`, `clickable`, `scroll`, `RoundedCornerShape`, gestures, `HoverableKt`, … |

The **granular upstream Compose modules at version 1.10.4 are still resolved and used** (they are dependencies of the forks and are present in the offline cache): `androidx.compose.runtime:runtime-android:1.10.4` (state, `@Composable`), `androidx.compose.ui:ui-unit-android:1.10.4` (`dp`, `sp`, `Dp`), `ui-geometry-android`, `ui-util-android`, `androidx.compose.foundation:foundation-layout-android:1.10.4` (`Column/Row/Box/Arrangement/fillMaxSize/…`), `androidx.compose.animation:animation-android:1.10.4` + `animation-core-android` (`AnimatedContent`, `fadeIn`, `spring`). Also transitively: `androidx.activity:activity-compose:1.10.1`, `androidx.fragment:fragment-compose:1.8.9`, `androidx.lifecycle:*:2.10.0`, `kotlinx-coroutines-android:1.9.0`.

**Practical rule:** write ordinary Jetpack Compose imports (`androidx.compose.ui.Modifier`, `androidx.compose.foundation.layout.*`, …). The packages exist — they are served by the PICO forks. Do **not** add the excluded aggregate artifacts or a Compose BOM yourself; the `exclude` block is what prevents duplicate-class collisions. Before adding any new dependency, confirm it exists under `~/.gradle/caches/modules-2/files-2.1/` (offline build fails otherwise). Notably **`androidx.compose.material3` is not in the cache and is not on the classpath** — the PICO design library `com.pico.spatial.ui.design.*` is the Material-3-style component set to use instead (§4).

### 1.3 Inspect the SDK yourself (no docs needed)

```sh
JAVAP=$HOME/.local/share/mise/installs/java/temurin-21/bin/javap
AAR=~/.gradle/caches/modules-2/files-2.1/com.pico.spatial.ui/design/6.3.4/3cdb150cb11a3cab91ba42e97cfaeb39a09e10bc/design-6.3.4.aar
mkdir -p /tmp/pico-inspect && unzip -oq "$AAR" -d /tmp/pico-inspect/design
unzip -l /tmp/pico-inspect/design/classes.jar | grep -E "design/(ButtonKt|TextKt|SwitchKt)"
$JAVAP -classpath /tmp/pico-inspect/design/classes.jar com.pico.spatial.ui.design.ButtonKt
```

Key AAR locations (hashes may differ in a fresh checkout; find by artifact name):

- `com.pico.spatial.ui/design/6.3.4/*/design-6.3.4.aar` — `Button`, `Text`, `Icon`, `Switch`, `PicoTheme`, `TabBar`, `Subwindow`, `Augment` is in the foundation AAR.
- `com.pico.spatial.ui/platform/6.3.4/*/platform-6.3.4.aar` — `SpatialLaunchActivity` (in `…platform.stub`), haptics/audio locals, `ViewPoint`, `Material`, `SpatialNavigator`, resize types.
- `com.pico.spatial.ui/foundation/6.3.4/*/foundation-6.3.4.aar` — `dsl.*` (`launch`, `DefaultWindowContainer`, `WindowContainer`, `Form`, `WorldScale`, `WindowContainerSize`), `window.Augment`, `geometry.*`, `hover.spatialHoverEffect`, `material.backgroundMaterial`.
- `com.pico.spatial.core/core/6.3.4/*/core-6.3.4.aar` — ECS, `AudioResource`.
- `com.pico.spatial.sense/sense/6.3.4/*/sense-6.3.4.aar`, `com.pico.spatial.tracking/tracking/6.3.4/*/tracking-6.3.4.aar` — eye/hand tracking and anchors (not needed for the basic look+pinch UI path).

No `-sources.jar` is published for these artifacts; `javap` on the `*Kt` facades gives the exact JVM signatures (Kotlin default arguments appear as `…$default` bridges; named-argument call shapes below are taken from compiling code).

---

## 2. Application entry, Activity and manifest

### 2.1 Application — one `launch { }` call

Template file `app/src/main/kotlin/com/example/spacepro/platform/SpatialApplication.kt` (verbatim pattern):

```kotlin
package com.example.spacepro.platform

import android.app.Application
import com.example.spacepro.mainApp
import com.example.spacepro.state.SpatialStarterController
import com.pico.spatial.ui.foundation.dsl.launch

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        SpatialStarterController.shared.restoreAppearance(getSharedPreferences("appearance", MODE_PRIVATE))
        launch(::mainApp)
    }
}
```

`launch` is the top-level extension `fun Application.launch(block: (SpatialAppScope) -> Unit)` in `com.pico.spatial.ui.foundation.dsl` (bytecode: `SpatialAppScopeKt.launch(Application, Function1)`). You can also write `launch { wordSpaceApp(this) }` as `gazedrop-xr` does. The block builds the **window graph** (§3); it is not a Composable itself.

Reference variants: `~/persona/android/spacepro/.../platform/PersonaSpatialApplication.kt` calls `SpatialAppController.shared.bootstrap(applicationContext)` before `launch(::personaSpatialApp)`; `gazedrop` starts its controller with the application context first. Keep singletons free of Activity references.

### 2.2 LaunchActivity — extend `SpatialLaunchActivity`, wire back

`com.pico.spatial.ui.platform.stub.SpatialLaunchActivity` extends `com.pico.spatial.ui.platform.stub.SpatialStubActivity` which extends **`androidx.fragment.app.FragmentActivity`** (so the Android 13+ `OnBackInvokedDispatcher` is available). Template `platform/LaunchActivity.kt` (verbatim):

```kotlin
package com.example.spacepro.platform

import android.os.Build
import android.os.Bundle
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import com.example.spacepro.state.SpatialStarterController
import com.pico.spatial.ui.platform.stub.SpatialLaunchActivity

class LaunchActivity : SpatialLaunchActivity() {
    private var backCallback: OnBackInvokedCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = OnBackInvokedCallback {
                val handled = SpatialStarterController.shared.handleSpatialBackNavigation()
                if (!handled) {
                    finish()
                }
            }
            backCallback = callback
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                callback,
            )
        }
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = backCallback
            if (callback != null) {
                try {
                    onBackInvokedDispatcher.unregisterOnBackInvokedCallback(callback)
                } catch (_: Throwable) {
                    // Ignore if dispatcher already detached.
                }
                backCallback = null
            }
        }
        super.onDestroy()
    }
}
```

`minSdk = 35` makes the TIRAMISU guard always true, but keep it. Do not override the deprecated `onBackPressed`. Persona's root fallback uses `moveTaskToBack(true)` instead of `finish()` — either is acceptable; the template's `finish()` is the clean close path.

### 2.3 Manifest — exact required metadata

Template `app/src/main/AndroidManifest.xml` (this is the known-good baseline; the spatial lint's `SP-ANDROID-001`/`SP-PXRC-R1001` checks pass on it):

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-feature
        android:name="android.hardware.vr.headtracking"
        android:required="false"
        android:version="1" />

    <!-- When enabling SensePack / TrackingPack inside a Full Space Stage, declare and request
         com.picovr.permission.SPATIAL_DATA, HAND_TRACKING, EYE_TRACKING, or ETFR at runtime.
         The look+pinch Compose UI path does NOT need these permissions. -->

    <application
        android:name=".platform.SpatialApplication"
        android:allowBackup="false"
        android:hardwareAccelerated="true"
        android:theme="@android:style/Theme.Translucent.NoTitleBar.Fullscreen"
        android:enableOnBackInvokedCallback="true"
        android:icon="@mipmap/ic_spatial_launcher"
        android:label="@string/app_name"
        android:roundIcon="@mipmap/ic_spatial_launcher"
        android:supportsRtl="true">

        <!-- Required by PICO Spatial SDK 6.3.4+ for experimental Spatial UI APIs -->
        <meta-data
            android:name="pico.spatial.use_experimental_api"
            android:value="1" />

        <!-- PXRC-Package-R1001 3-layer 1024x1024 Spatial 3D Icon + SDF depth masks -->
        <meta-data
            android:name="icon.3d.list"
            android:resource="@array/icon_3d_list" />
        <meta-data
            android:name="icon.sdf.list"
            android:resource="@array/icon_sdf_list" />

        <activity
            android:name=".platform.LaunchActivity"
            android:configChanges="screenSize|smallestScreenSize|screenLayout|orientation|density|uiMode|keyboardHidden|navigation|keyboard"
            android:exported="true"
            android:launchMode="singleTask">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>

            <!-- Meta-data configures the DEFAULT container hosted by this LaunchActivity. -->
            <meta-data
                android:name="pico.spatial.windowcontainer.id"
                android:value="MainPlanarWindow" />
            <!-- 1 = Form.Planar, 2 = Form.Volumetric -->
            <meta-data
                android:name="pico.spatial.windowcontainer.style"
                android:value="1" />
            <meta-data
                android:name="pico.spatial.windowcontainer.defaultsize"
                android:value="1120x680" />
            <meta-data
                android:name="pico.spatial.windowcontainer.defaultsize.unit"
                android:value="dp" />
            <meta-data
                android:name="pico.spatial.windowcontainer.worldscaletype"
                android:value="1" />
            <meta-data
                android:name="pico.spatial.windowcontainer.materialbackground"
                android:value="1" />
        </activity>
    </application>
</manifest>
```

Metadata key reference (keys seen in the four working apps + lint analyzer):

| Key | Where | Value / meaning |
| --- | --- | --- |
| `pico.spatial.use_experimental_api` | `<application>` | `1` — required by SDK 6.3.4+ Spatial Compose; missing → lint error `SP-ANDROID-001`. |
| `icon.3d.list` / `icon.sdf.list` | `<application>` | `@array/...` — layered 3D launcher icon + SDF masks (§9). |
| `pico.spatial.windowcontainer.id` | launcher `<activity>` | String id of the default container (template `MainPlanarWindow`; persona uses its main window id). |
| `pico.spatial.windowcontainer.style` | activity | `1` = Planar, `2` = Volumetric, `3` = Full Stage (persona comment). |
| `pico.spatial.windowcontainer.defaultsize` + `.unit` | activity | e.g. `1120x680` + `dp`. |
| `pico.spatial.windowcontainer.worldscaletype` | activity | integer scale mode (template/persona use `1`). |
| `pico.spatial.windowcontainer.materialbackground` | activity | `1` = system material background on the default window. |
| `pico.spatial.windowcontainer.resizetype` | activity (persona) | `2` used for content-size resize; the in-code `resizeType` is authoritative for DSL containers. |

The template's application theme `@android:style/Theme.Translucent.NoTitleBar.Fullscreen` works with `SpatialLaunchActivity` (a FragmentActivity) and no AppCompat theme is needed despite the appcompat dependency. Persona instead defines `@style/Theme.PersonaSpacePro` and sets it on both `<application>` and the activity; either approach compiles and runs.

### 2.4 Renaming to the product package `io.github.boulea7.wordspace`

When WordSpace takes over: change `namespace` and `applicationId` in `app/build.gradle.kts`; move the Kotlin tree from `app/src/main/kotlin/com/example/spacepro/` to `app/src/main/kotlin/io/github/boulea7/wordspace/` and rewrite package declarations/imports; the manifest's relative `.platform.SpatialApplication` / `.platform.LaunchActivity` then resolve under the new namespace automatically; set `app_name` to `空间单词卡` in `res/values/strings.xml` (and English in `values-en`). `android.nonTransitiveRClass=true` means any `R` import becomes `io.github.boulea7.wordspace.R`. The PICO SDK packages and all `com.pico.spatial.*` imports are unaffected.

---

## 3. The window model — three distinct mechanisms (use the right one)

This is the most important architectural section for the contest multi-window requirement. There are **three** things that look like "windows":

1. **`DefaultWindowContainer { }`** — the primary window hosted by `LaunchActivity` (configured by the activity meta-data). Exactly one per app graph.
2. **`WindowContainer(id = …) { }`** — additional OS-level spatial windows/volumes declared in the app graph. They exist as registered containers and are **opened at runtime via `SpatialNavigator`** (or the `Context.openWindowContainer` extension). This is the mechanism gazedrop, persona and holovoice use for their pop-out windows; it is the correct one for WordSpace's second live stats window.
3. **`Subwindow(placement = …) { }`** — a lightweight spatial side-panel *composed inside the current window* (PICO design component). The template's inspector uses this and toggles it with Compose state. Good for transient detail panels; dismissed by state or the back callback.

Optionally **`Stage(id, immersion = Immersion(…)) { }`** + `navigator.openStage(…)` for a Full Space MR stage (not needed for the vocabulary loop).

### 3.1 The template app graph (verbatim from `Main.kt`)

```kotlin
package com.example.spacepro

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import com.example.spacepro.state.SpatialStarterController
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.platform.LocalControllerHapticConfiguration
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize
import com.pico.spatial.ui.foundation.dsl.WorldScale
import com.pico.spatial.ui.platform.resize.ContainerResizeType

const val VOLUMETRIC_BOX_ID = "SpaceProVolumetricDemo"

fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer {
            PicoTheme {
                CompositionLocalProvider(
                    LocalControllerHapticConfiguration provides ZeroHoverBuzzHapticConfiguration,
                ) {
                    SpatialWorkspaceRoot(controller = SpatialStarterController.shared)
                }
            }
        }

        // Secondary volumetric WindowContainer registered in the spatial scene graph.
        WindowContainer(
            id = VOLUMETRIC_BOX_ID,
            resizeType = ContainerResizeType.ContentSize,
            defaultSize = WindowContainerSize(width = 640.dp, height = 480.dp, depth = 480.dp),
            form = Form.Volumetric,
            worldScale = WorldScale.Fixed,
            enableMaterialBackground = false,
        ) {
            PicoTheme {
                // ...content; the lambda receiver is WindowContainerScope (has .bundle)
            }
        }
    }
```

The exact imports for the DSL calls above are:

```kotlin
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize
import com.pico.spatial.ui.foundation.dsl.WorldScale
import com.pico.spatial.ui.platform.resize.ContainerResizeType
```

Verified call shapes and enum values (from `javap`):

- `WindowContainerSize(width: Dp, height: Dp, depth: Dp = …)` — the bytecode constructor is `(float, float, float, LengthUnit)` with default-argument bridge; both 2-arg (`WindowContainerSize(width = 960.dp, height = 680.dp)`, persona/holovoice) and 3-arg (`depth = 480.dp`, template) calls compile.
- `Form` enum: `Automatic`, `Planar`, `Volumetric`.
- `WorldScale` enum: `Automatic`, `Dynamic`, `Fixed`. Planar pop-outs in the reference apps use `WorldScale.Dynamic`; the template's fixed volume uses `WorldScale.Fixed`.
- `ContainerResizeType` enum: `Automatic`, `ContentMinSize`, `ContentSize`.
- Named parameters used across the four apps: `id`, `form`, `defaultSize`, `resizeType`, `worldScale`, `enableMaterialBackground` (`Boolean`). Other available (defaulted) parameters: `defaultResizeRestriction: ContainerResizeRestriction`, `volumeAlignment: VolumeAlignment`, `defaultVolumeBasePanelType: VolumeBasePanelType`, `defaultCaptionBarType: CaptionBarType`, `placement: (PlacementContext) -> Placement`, `targetActivity: Class<out ComponentActivity>?`. There is also a properties-lambda overload: `WindowContainer(id, form) { ContainerProperties.() -> … }`.
- The trailing content lambda has receiver **`WindowContainerScope`** (extends `SpatialContainerScope` + `WindowContainerConstraintsScope`). It exposes `val bundle: android.os.Bundle` (the extras passed at open time — persona reads `bundle?.getString(EXTRA_MACHINE_ID)` inside the container content) and the member extension `Modifier.windowConstraints(…)` (§5.4).
- `DefaultWindowContainer` takes only the content lambda (receiver `WindowContainerScope`); its background is governed by the activity manifest metadata / `LocalIsMaterialBackgroundEnabled`.

**Important honest note:** the template declares the `SpaceProVolumetricDemo` container but never calls an open API for it (grep confirms the id appears only at its declaration). The second window the template actually exercises end-to-end is the in-composition `Subwindow` (§3.2). To open a declared `WindowContainer` at runtime, use the navigator pattern below (proven in gazedrop/persona/holovoice and compile-checked for this repo).

### 3.2 Opening and closing a second `WindowContainer` (the stats dashboard pattern)

From any Composable:

```kotlin
import android.os.Bundle
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator

@Composable
fun OpenStatsButton(onClick: () -> Unit) {
    val navigator = LocalSpatialNavigator.current
    Button(onClick = {
        runCatching {
            navigator.openWindowContainer(
                STATS_WINDOW_ID,   // same id string used in WindowContainer(id = …)
                STATS_WINDOW_ID,   // tag: use a stable tag for a singleton; persona uses per-session tags
                Bundle(),          // delivered to the container as WindowContainerScope.bundle
            )
        }
    }) { Text("Open stats window") }
}

// Inside the stats container's own content, close itself:
@Composable
fun StatsWindowContent() {
    val navigator = LocalSpatialNavigator.current
    // …
    Button(onClick = { navigator.closeWindowContainer(STATS_WINDOW_ID, STATS_WINDOW_ID) }) {
        Text("Close")
    }
}
```

Exact import: `com.pico.spatial.ui.platform.containers.LocalSpatialNavigator` (a `ProvidableCompositionLocal<SpatialNavigator>` declared in `SpatialNavigatorKt`). The `SpatialNavigator` interface also provides `closeWindowContainer()`, `minimizeWindowContainer(id, tag): Boolean`, `restoreWindowContainer(id, tag): Boolean`, and the suspend `openStage(id, StageStyle, Bundle, UpperLimbRenderMode): OpenStageResult` / `closeStage()`.

From non-Compose code (e.g. a controller holding `Context`, an intent handler, a LaunchActivity):

```kotlin
import android.content.Context
import android.os.Bundle
import com.pico.spatial.ui.platform.containers.openWindowContainer
import com.pico.spatial.ui.platform.containers.closeWindowContainer

fun openStatsWindow(context: Context) {
    try {
        context.openWindowContainer(id = STATS_WINDOW_ID, tag = STATS_WINDOW_ID, bundle = Bundle())
    } catch (_: RuntimeException) {
        // No PICO window-container manager (e.g. plain Android preview) — degrade gracefully.
    }
}

fun closeStatsWindow(context: Context) {
    context.closeWindowContainer(STATS_WINDOW_ID, STATS_WINDOW_ID)
}
```

These are top-level `Context` extensions in package `com.pico.spatial.ui.platform.containers` (facade `SpatialNavigatorKt`); the `bundle` parameter has a default, so `context.openWindowContainer(id, tag)` also works (persona's voice-orb window). Real call sites to copy:

- `~/Developer/Personal/gazedrop-xr/android/app/src/main/kotlin/dev/gazedrop/xr/ui/GazeDropHudScreen.kt` (`navigator.openStage(...)`), `…/ui/GazeDropCapsuleInspectorWindow.kt` (`navigator.closeWindowContainer(GAZEDROP_CAPSULE_WINDOW_ID, GAZEDROP_CAPSULE_WINDOW_ID)`).
- `~/persona/android/spacepro/src/main/kotlin/persona/spacepro/hooks/PicoOsHooks.kt` (`Context.openWindowContainer` with a `Bundle` carrying `machine_id`/`session_id`; the container reads them via `bundle` in `Main.kt`).
- `~/Developer/Personal/netsight-mr/android/app/src/main/kotlin/dev/netsight/mr/ui/NetSightHudScreen.kt` line ~150 and `…/ui/VideoStreamWindowScreen.kt` line ~65.

Recommended WordSpace topology: **main learning window = `DefaultWindowContainer`** (card flow, SM-2 controls); **stats dashboard = a declared planar `WindowContainer(id = "wordspace_stats", …)` opened from a button in the main window and/or from the back/nav surface**, content reading the same singleton controller. A `Subwindow` is fine for a transient "session summary" panel.

### 3.3 State sharing between windows

All containers of one app run in the **same process and same Application**, so a process-wide controller with Compose state is the sharing mechanism — exactly the template's `SpatialStarterController.shared`:

```kotlin
class WordSpaceController {
    var dueCount by mutableIntStateOf(0)
        private set
    var statsOpen by mutableStateOf(false)
        private set
    // …deck state, review queue, etc.

    companion object { val shared: WordSpaceController = WordSpaceController() }
}
```

Every window's Composables read `WordSpaceController.shared.dueCount` etc.; mutating state recomposes all windows currently composed (the template proves main + `Subwindow` share `commitCount`/`audioCueCount`; persona's four containers share `SpatialAppController.shared`). Persist settings with `SharedPreferences` + `apply()` (template `restoreAppearance`/`chooseOpaqueSurfaces`); persist learning data with `org.json` + atomic temp-file-and-rename writes (no Room/ksp). Pass per-open parameters through the `Bundle` and read `WindowContainerScope.bundle`; do not stash Activity references in the singleton.

### 3.4 In-composition `Subwindow` (template inspector)

Template usage in `Main.kt` (inside the root `Box`, conditional on controller state):

```kotlin
import com.pico.spatial.ui.design.windows.Subwindow
import com.pico.spatial.ui.design.windows.SubwindowPlacement
import com.pico.spatial.ui.platform.ViewPoint

if (controller.inspectorOpen) {
    Subwindow(
        followViewpoints = followPoints,                 // Set<ViewPoint>, e.g. setOf(ViewPoint.Front, ViewPoint.Right)
        placement = SubwindowPlacement.Right,             // Default | Left | Right
        focusable = true,
    ) {
        SpatialInspectorSubwindowContent(/* … */)        // content: @Composable BoxScope.() -> Unit
    }
}
```

`Subwindow` signature (javap `SubwindowKt`): `Subwindow(rotation: Rotation3D = …, followViewpoints: Set<ViewPoint>, placement: SubwindowPlacement, offset: DpOffset3D = …, focusable: Boolean = false, content: @Composable BoxScope.() -> Unit)`. The template's content root is a `Column` with an explicit `Modifier.width(360.dp)` + glass surface + padding. Persona's minimal real usage (`MainCockpitWindow.kt`):

```kotlin
Subwindow(
    followViewpoints = setOf(ViewPoint.Front, ViewPoint.Right),
    placement = SubwindowPlacement.Right,
) { CockpitDetail(…) }
```

Lifecycle rule (lint CE-011): every Subwindow/panel needs a working dismiss path — the template wires both the in-content Close button (`controller.closeInspector()`) and the system back callback (`handleSpatialBackNavigation()` closes the inspector first).

### 3.5 `Augment` — anchored floating ornament/pill

The template's bottom status+actions pill (never top-anchored):

```kotlin
import com.pico.spatial.ui.foundation.geometry.DpOffset3D
import com.pico.spatial.ui.foundation.geometry.NormalizedPoint3D
import com.pico.spatial.ui.foundation.window.Augment
import com.pico.spatial.ui.foundation.window.AugmentContentAlignment
import com.pico.spatial.ui.platform.ViewPoint

Augment(
    anchor = NormalizedPoint3D.Bottom,
    alignment = AugmentContentAlignment.TopCenter,
    offset = DpOffset3D(x = 0.dp, y = (-24).dp, z = 24.dp),
    followViewpoints = followPoints,                    // setOf(ViewPoint.Front, ViewPoint.Left/Right)
    cornerRadius = SpatialTokens.RadiusPill,            // 999.dp
    enableMaterialBackground = !controller.opaqueSurfaces,
) {
    Row(/* glass pill content */) { … }
}
```

- `NormalizedPoint3D` presets: `Top`, `TopLeft`, `TopRight`, `TopCenter`? (alignment type carries TopCenter), `Bottom`, `BottomLeft`, `BottomRight`, `BottomFront/Back` variants, `Center`, `Left`, `Right`, `Front`, `Back` (and combinations). Constructor `NormalizedPoint3D(x: Float, y: Float, z: Float)` exists.
- `AugmentContentAlignment` is a packed 2D alignment with presets `TopLeft`, `TopCenter`, `TopRight`, `Center`, …
- `DpOffset3D(x: Dp = 0.dp, y: Dp = 0.dp, z: Dp = 0.dp)` (JVM ctor takes three floats + default marker).
- Two offset overloads exist (Dp or `IntOffset3D`). `cornerRadius` is a Dp.
- Ergonomics/lint guidance: ornaments anchor at the bottom/front, not the top (the kit's web rule `SP-WEBSPATIAL-001` bans top anchors; the template enforces the same convention in Compose).

### 3.6 `Stage` (Full Space, optional)

```kotlin
import com.pico.spatial.ui.foundation.dsl.Immersion
import com.pico.spatial.ui.foundation.dsl.Stage

Stage(id = "WordSpaceStage", immersion = Immersion(0, 0, 100)) {
    PicoTheme { /* full-space content */ }
}
// open:
scope.launch { runCatching { navigator.openStage(id, StageStyle.Mixed, Bundle(), UpperLimbRenderMode.Default) } }
```

`Immersion(…)`, `StageStyle` (`com.pico.spatial.ui.platform.containers.StageStyle`), `UpperLimbRenderMode` (`com.pico.spatial.ui.platform.ability`) are used by gazedrop/holovoice. WordSpace's learning loop stays in window containers; skip Stage unless a later MR mode is added.

---

## 4. PICO design-system components (the components to use)

All components below are in the `com.pico.spatial.ui.design` package (AAR `design-6.3.4.aar`). They are the spatial-adapted equivalents of Material components and already wire gaze-hover visuals, pinch/trigger activation, haptics configuration and the PICO indication. Lint rule **CE-010** warns when generic controls are redrawn instead of these.

### 4.1 Theme

```kotlin
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.defaultColorScheme

PicoTheme { /* every screen in every container must be wrapped */ }

// Optional branded scheme (persona SpatialThemeTokens.kt, compile-checked):
private val WordSpaceColors = defaultColorScheme(
    labelPrimary = Color(0xFF191B1F),
    labelSecondary = Color(0xFF41454B),
    labelTertiary = Color(0xFF545A61),
    labelQuaternary = Color(0xFF636970),
    labelPrimaryLight = Color.White,
    fillPrimary = Color(0xFF26292D),
    fillSecondary = Color(0x14000000),
    fillTertiary = Color(0x0C000000),
    dividerLine = Color(0x171A1C20),
)
PicoTheme(colorScheme = WordSpaceColors) { … }
```

`PicoTheme(colorScheme: ColorScheme = …, typography: Typography = …, content: @Composable () -> Unit)`. Inside content, `PicoTheme.colorScheme` and `PicoTheme.typography` (e.g. `PicoTheme.typography.bodyLargeMultiline`, `.titleLarge`, `.labelMedium`) are available as `@Composable` accessors (persona defines `spatialBodyStyle()` etc. as `@Composable` helpers copying these). The template instead passes explicit `color`/`fontSize`/`fontWeight` to `Text` with its own `SpatialTokens` scale — both approaches compile; for WordSpace keep the template's explicit token scale for the white glass design.

`LocalContentColor` is **`com.pico.spatial.ui.design.LocalContentColor`** (a `ProvidableCompositionLocal<Color>`), used for icon tint: `Icon(..., tint = LocalContentColor.current)`. There is no `androidx.compose.material3.LocalContentColor` on the classpath.

### 4.2 Text

```kotlin
import com.pico.spatial.ui.design.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

Text(
    text = "apple",
    modifier = Modifier,
    color = SpatialTokens.TextPrimary,          // Color = Color.Unspecified default
    fontSize = 34.sp,
    fontWeight = FontWeight.SemiBold,           // FontWeight.Medium / Normal / Bold …
    // fontStyle, fontFamily, letterSpacing, textDecoration, textAlign, lineHeight,
    // maxLines = Int = Int.MAX_VALUE, overflow = TextOverflow.Clip,
    // style: TextStyle = …, onTextLayout: (TextLayoutResult) -> Unit
)
```

The facade also accepts `AnnotatedString` and inline content maps. Practical spatial scale from the template (verified against the lint's CE-002 readable-type checks): display `34.sp` SemiBold, title `22.sp` SemiBold, body `17.sp` Medium, meta `15.sp` Medium. Avoid below `15.sp` and avoid light weights on micro-OLED.

### 4.3 Button / IconButton

```kotlin
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults

Button(
    onClick = { /* deliberate commit; fire haptic + cue here */ },
    modifier = Modifier.spatialHitTarget(),    // sizeIn(minWidth=60.dp, minHeight=60.dp)
    enabled = true,
    colors = ButtonDefaults.buttonColors(
        containerColor = SpatialTokens.AccentSurface,   // 0xFF303C37 deep warm ink
        contentColor = SpatialTokens.AccentInk,        // 0xFFF9FAF8
    ),
    // size = ButtonDefaults.Regular,  (Min | Small | Regular | Max; *WithIcon variants)
    // shape = …, contentPadding = ButtonDefaults.defaultButtonPadding,
    // interactionSource = remember { MutableInteractionSource() },
) {
    Text("Flip card", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
}
```

`ButtonDefaults.buttonColors(containerColor: Color, contentColor: Color, …)` is the explicit-color overload used everywhere in the template; the no-arg `@Composable ButtonDefaults.buttonColors()` picks up `PicoTheme.colorScheme`. `Button`'s content is `@Composable RowScope.() -> Unit` (so you can place `Icon` + `Text` with `Arrangement.spacedBy`).

Icon-only button:

```kotlin
import com.pico.spatial.ui.design.IconButton
IconButton(
    onClick = { … },
    modifier = Modifier.spatialHitTarget(),
    colors = ButtonDefaults.buttonColors(containerColor = …, contentColor = …),
    size = ButtonDefaults.Regular,
    shape = RoundedCornerShape(16.dp),
    enabled = true,
) { Icon(PicoIcons.Filled.Microphone, "Pronounce", tint = LocalContentColor.current) }
```

`IconButtonKt.IconButton(onClick, modifier, colors: ButtonColors, size: ButtonSize, shape: Shape, enabled: Boolean, interactionSource, content)`.

Color hierarchy used by the template (copy into WordSpace tokens): primary action deep ink `#303C37` / ink text `#F9FAF8`; secondary glass `#F1F2EF` with `#252928` text; destructive `#F3E6E2` surface / `#96392F` ink; success `#E2EEE5` / `#325740`. CE-014 warns when a button fill blends into its parent surface — keep the deep accent for the single primary action per screen.

### 4.4 Icon and the PicoIcons vector sets

```kotlin
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.filled.Grid      // extension property import REQUIRED
import com.pico.spatial.ui.design.icons.filled.Gear
import com.pico.spatial.ui.design.icons.filled.Cube
import com.pico.spatial.ui.design.LocalContentColor

Icon(
    imageVector = PicoIcons.Filled.Grid,   // receiver PicoIcons.Filled; property Grid from GridKt
    contentDescription = "工作台",          // always provide for gaze/semantics
    tint = LocalContentColor.current,       // or an explicit Color
    modifier = Modifier.size(24.dp),
)
```

The icon properties are **extension properties on the `PicoIcons.Filled` / `PicoIcons.Outlined` singleton objects** (javap: `GridKt.getGrid(PicoIcons$Filled)`), so the per-icon import (`…icons.filled.Grid`) is mandatory even though `PicoIcons` itself is imported. This is exactly the Jetpack Material Icons pattern.

Available sets in 6.3.4 (listed from the AAR):

- `PicoIcons.Filled.*` (49): `Grid, Gear, Settings, Cube, Hand, Controller, ControllerLeft, ControllerRight, Keyboard, Mouse, Stylus, Microphone, MicrophoneA, MicrophoneSlash, Mute, VolumeLoud, VolumeLoudest, VolumeMin, VolumeNone, Clock, Bulb, Sun, Camera, Image, Download, Info, Question, ExclamationMark, Lock, Message, MessageSlash, People, PeoplePlus, PeopleMinus, PeopleSlash, Users, Audio, Body, Game, Travel, Sofa, Mountain, Tools, Thumb, Report, Fireworks, Fisheye, Swift, PlayerContrastRatio`.
- `PicoIcons.Outlined.*` (~90), addressed as `PicoIcons.Outlined.Book` with `import com.pico.spatial.ui.design.icons.outlined.Book`: `Book, Article, Article2, Text, List, ListSortDown, Search, CheckCircle, Check, Plus, Minus, MinusCircle, Delete, Edit, Undo, ArrowLeft, ArrowRight, ArrowUp, ArrowDown, ArrowCircleRight, ArrowUpCircle, Home, Folder, FolderPlus, FolderLock, FolderArrowDown, Folder2, Cloud, Download, Share, ShareScreen, ShareStop, Eye, EyeSlash, Clock, Bell, Info, Lock, Message, Phone, PeopleCircle, Camera3d, Picture, PictureDouble, ScanCode, ScanCodeEye, PlayerPlay, PlayerPause, PlayerPrevious, PlayerNext, Recording, Headphone, Wifi6, Vr180, Vr360, Hmd, HmdSlash, HmdDashed, Cube, Grid, Stack, Link, Parameter, ZoomIn, ZoomOut, Expand, Collapse, Crop, Computer, Tv, Usb, BatteryFull, BatteryMedium, BatteryLow, BatteryEmpty, Bluetooth, Female, Male, MCircle, ACircle, A, Live, Panoramic, Planet, ThumbUp, ThumbDown, Ellipsis, ExclamationMark, ArrowList, ArrowLongDown, ArrowLongLeft, ArrowLongRight, ArrowLongUp, ArrowOutsideRight, ArrowOutsideUp, ArrowRelative, Pico, Original, RectangleList, Scissors`.
- There is **no `Close`/`X` vector** in 6.3.4. For close controls use a labeled `Button` ("关闭"), `PicoIcons.Outlined.ArrowLeft`/`Undo` for back, or `PicoIcons.Outlined.Delete` only for destructive delete.
- Drawable resources work too: `Icon(painter = painterResource(R.drawable.ic_xxx), contentDescription = …, tint = …)` with `import androidx.compose.ui.res.painterResource` (the `androidx.compose.ui.res` package is inside the PICO `ui-android` fork; persona uses this for its launcher-style vector drawables).

### 4.5 Switch

```kotlin
import com.pico.spatial.ui.design.Switch

Switch(
    checked = opaqueSurfaces,
    onCheckedChange = { opaque -> controller.chooseOpaqueSurfaces(opaque) },
    modifier = Modifier.spatialHitTarget().semantics { contentDescription = "减少透明度" },
    enabled = true,
    // colors: SwitchColors = SwitchDefaults… (default themed)
)
```

Signature: `Switch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, colors: SwitchColors = …, interactionSource: MutableInteractionSource = …)`. The template pairs it with a `Text("减少透明度")` in a `Row` with `Arrangement.SpaceBetween`.

### 4.6 TabBar (primary navigation)

```kotlin
import com.pico.spatial.ui.design.windows.TabBar

TabBar(followViewpoints = followPoints) {
    item(
        selected = route == WordSpaceRoute.LEARN,
        onClick = { haptic.confirmSelection(); audio.playSelectionCue(); controller.selectRoute(route) },
        mainContent = {
            Icon(PicoIcons.Filled.Grid, contentDescription = label, tint = LocalContentColor.current)
        },
        supportContent = { Text(label) },
    )
    // …more item(…) calls
}
```

`TabBar(followViewpoints: Set<ViewPoint> = …, …)`; the `TabBarScope.item(...)` parameters used by the template are `selected: Boolean`, `onClick: () -> Unit`, `mainContent: @Composable () -> Unit`, `supportContent: @Composable () -> Unit` (plus defaulted `modifier` and other slots). The template places `TabBar` as a sibling of the main `Column` inside the root `Box` so the native vertical rail sits at the window's leading edge; `followPoints` is `setOf(ViewPoint.Front, if (isRtl) ViewPoint.Right else ViewPoint.Left)` recomputed from `LocalLayoutDirection.current`. Use **one** TabBar as the single navigation authority (lint CE-012).

### 4.7 Other available design components (inventory, all in `com.pico.spatial.ui.design` unless noted)

`TextField` / `SearchField` (two `TextField` overloads: `value: String, onValueChange: (String)->Unit, modifier, label/placeholder/trailingIcon Composable slots, …` and `TextFieldValue` variant — use for the Anki-text paste/import screen), `CheckBox`, `Chips`/`Chip`, `Badge`/`BadgeDefaults`, `Divider`, `ListItem`, `NumberField`, `Slider`, `Stepper`, `SegmentControls`, `SideNavigation`, `TitleBar`, `Toolbar` (`…windows.ToolbarKt`), `ToggleButton`/`ToggleIconButton`, `Link`, `Option`, `CircularProgressIndicator`/`LinearProgressIndicator`, `ScrollIndicator`, `PageControl`, `DatePicker`/`DateRangePicker`/`Timepicker`, and in `com.pico.spatial.ui.design.windows`: `AlertDialog`, `Sheets` (bottom sheets), `Snackbar`/`SnackbarHostState`, `SpatialPopup`, `Coachmark`. Prefer these over hand-rolled equivalents (CE-010). For WordSpace's rating buttons the template's `Button` + tokens are the right building blocks; a `Slider` could drive TTS rate in settings; `TextField` for pasting import text.

---

## 5. Layout, typography and drawing primitives (standard `androidx.compose.*` — all present)

The template's imports are the authoritative list of what works:

```kotlin
// layout (androidx.compose.foundation:foundation-layout-android:1.10.4, real upstream module)
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape

// drawing / modifiers (PICO forks)
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight

// state / animation (real upstream runtime + animation 1.10.4)
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
```

Notes:

- `dp`/`sp` are the standard `androidx.compose.ui.unit` value classes from `ui-unit-android`; PICO geometry types (`DpOffset3D`, `WindowContainerSize`) accept them directly.
- Scrolling: put `Modifier.verticalScroll(rememberScrollState())` on a `Column` inside a bounded `weight(1f).fillMaxWidth()` area (template route content). Lint CE-008 requires overflow to have a bounded scroll container — never let long decks overflow a fixed column.
- `AnimatedContent(targetState = route, transitionSpec = { fadeIn(spec) togetherWith fadeOut(spec) })` works with the forked runtime; the template's spring is `spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)`.
- `clickable` with `Role.Button` and `selectable` are in the PICO foundation fork (1854 androidx classes incl. `ClickableKt`, `HoverableKt`, gestures).
- `LocalContext.current` returns the Android Context (verified `AndroidCompositionLocals_androidKt.getLocalContext()` in the fork). Use it for `TextToSpeech`, SharedPreferences, file paths, SAF.
- Window size constraints inside a container scope (used by persona/holovoice, compile-checked):

```kotlin
// Only inside DefaultWindowContainer { } / WindowContainer(id=…) { } content (receiver scope):
Modifier.windowConstraints(minWidth = 1080.dp, minHeight = 680.dp)
Modifier.windowConstraints(width = 540.dp, height = 520.dp, depth = 360.dp) // exact 3D size overload
// Top-level equivalent anywhere:
import com.pico.spatial.ui.platform.resize.windowContainerConstraints
Modifier.windowContainerConstraints(
    minWidth = 840.dp, minHeight = 560.dp, minDepth = 0.dp,
    maxWidth = Dp.Infinity, maxHeight = Dp.Infinity, maxDepth = Dp.Infinity,
)
```

---

## 6. Eye-gaze + pinch input, hover feedback and hit targets

### 6.1 What you get for free

The PICO design controls (`Button`, `IconButton`, `Switch`, `TabBar` items, `CheckBox`, `Chips`, …) are built on the spatial input pipeline: gaze/ray focus drives the hover state (PICO indication + `SpatialHoverEffect`), and a hand pinch or controller trigger fires `onClick`. The template contains **no `pointerInput`/gesture code at all** and its buttons work with look+pinch — prefer this path. Keyboard/controller equivalents (focus + enter/trigger) come along for free.

### 6.2 Suppress hover buzz (project redline)

Wrap the root content in the haptic configuration local (template `Main.kt` + `spatial/SpatialHapticFeedback.kt`):

```kotlin
import androidx.compose.runtime.CompositionLocalProvider
import com.pico.spatial.ui.platform.ControllerHapticConfiguration
import com.pico.spatial.ui.platform.HandControllerHapticType
import com.pico.spatial.ui.platform.LocalControllerHapticConfiguration

val ZeroHoverBuzzHapticConfiguration: ControllerHapticConfiguration =
    ControllerHapticConfiguration(
        hover = HandControllerHapticType.None,
        press = HandControllerHapticType.None,
        step = HandControllerHapticType.None,
        none = HandControllerHapticType.None,
    )

// In the window content:
CompositionLocalProvider(
    LocalControllerHapticConfiguration provides ZeroHoverBuzzHapticConfiguration,
) { /* screens */ }
```

`ControllerHapticConfiguration(hover, press, step, none)` is a plain data class; `HandControllerHapticType.None` is a preset companion value. This prevents passive gaze sweeps from vibrating controllers. Deliberate commits still get the explicit custom pulse in §8.

### 6.3 Custom hover highlight on non-button surfaces

For custom cards/rows that should show the native gaze-hover treatment, chain the PICO hover modifier **before** `clickable` (verified pattern from `~/persona/.../ui/AgentsPane.kt` and `SpatialThemeTokens.kt`; compile-checked):

```kotlin
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect

Modifier
    .spatialHoverEffect()                       // no-arg: default style + enabled (defaulted overload)
    .clickable(role = Role.Button, onClick = { … })
```

The no-arg call resolves to `SpatialHoverEffectStyleKt.spatialHoverEffect(Modifier, SpatialHoverStyle, Boolean)` with defaults. The richer overload in `SpatialHoverEffectKt` takes a trailing lambda `SpatialHoverEffectRootScope.(SpatialHoverEffectContext) -> Unit` for custom animation; related APIs: `SpatialHoverEffectGroup`, `SpatialHoverEffectStyle`, `DisableSpatialHoverEffect`, `HoverAnimationDefaults`, and `isSupportSpatialHoverEffect()`. Low-level pointer/gesture APIs (`pointerInput`, `detectTapGestures`, `draggable`) remain available from the forked foundation; PICO spatial hit-testing lives in `com.pico.spatial.ui.foundation.spatialhittest` and pointer interaction extras in `com.pico.spatial.ui.input.pointer` (e.g. `HandController.toHandController(InteractionKindExtra)`). Eye/hand tracking data itself requires the sense/tracking artifacts + runtime permissions (`com.picovr.permission.HAND_TRACKING` / `EYE_TRACKING` / `SPATIAL_DATA`) — not required for UI activation.

### 6.4 Hit targets and spacing (lint-enforced)

```kotlin
fun Modifier.spatialHitTarget(): Modifier =
    this.sizeIn(minWidth = 60.dp, minHeight = 60.dp)
```

Apply to every `Button`/`IconButton`/`Switch`/custom clickable (the template applies it to all buttons and the Switch). Token rules from `SpatialTokens`: minimum hit `60.dp`; gap between adjacent controls `16.dp` (`GapMin`); separation before destructive actions `24.dp` (`DestructiveGap`); window padding `24.dp`; card padding `20.dp`. Lint rules `SP-ERG-001` (error, <60dp targets) and `SP-ERG-002` (warning, <16/24dp packing) scan Compose code. Add `contentDescription` to icon-only controls and to custom semantics nodes.

---

## 7. System material, liquid-glass surfaces and the no-black-border rule

There are two complementary, both proven, surface techniques. WordSpace's design language is the template's calibrated warm-white glass (technique B); technique A gives the true PICO system blur for window-level backgrounds.

### 7.1 System material background modifier

```kotlin
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.platform.Material

Modifier
    .fillMaxSize()
    .backgroundMaterial(enabled = true, material = Material.Thin)
    .background(Color(0x…))   // optional tint over the system material
```

`backgroundMaterial(Modifier, enabled: Boolean, material: Material, highlight: MaterialHighlight = …)` (last two defaulted). `Material` enum: `None, Regular, Thin, Thick, Thickest`. Real examples:

- `netsight-mr/.../ui/ToolbarSurface.kt`: `.shadow(6.dp, shape).clip(shape).backgroundMaterial(true, Material.Thin)` then a `drawWithCache` gradient facet + 1.4dp rounded edge stroke.
- `netsight-mr/.../ui/NetSightHudScreen.kt:161` and `VideoStreamWindowScreen.kt:88`: `.backgroundMaterial(true, Material.Thin)`.
- `gazedrop-xr/.../ui/GazeDropHudScreen.kt:112`: `.fillMaxWidth().backgroundMaterial(true, Material.Thin).background(Colors.ToolbarGlass)`.

Window-level material is also controlled by `WindowContainer(enableMaterialBackground = true/false)` and the manifest `materialbackground` meta-data; for View-level control there is `com.pico.spatial.ui.platform.MaterialKt.updateMaterialBackground(window, Material)` / `toggleMaterialBackground(window, Boolean)`, and the composition local `LocalIsMaterialBackgroundEnabled: ProvidableCompositionLocal<Boolean>`.

### 7.2 The template's calibrated glass modifier (use this for WordSpace cards)

From `tokens/SpatialTokens.kt` (already in the repo; adapt/extend into the WordSpace design tokens):

```kotlin
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

object SpatialTokens {
    val RadiusWindow = 32.dp
    val RadiusPanel = 22.dp
    val RadiusControl = 16.dp
    val RadiusPill = 999.dp

    // Calibrated frosted whites — translucent, never opaque #FFFFFF/#000000 slabs.
    val GlassWindow = Color(0xF4FEFEFD)
    val GlassSurface = Color(0xFFF1F2EF)
    val GlassElevated = Color(0xF3FCFCFB)
    val GlassPill = Color(0xB5E8EEEB)

    val FaceLight = Brush.linearGradient(
        0f to Color.White.copy(alpha = .32f),
        .42f to Color.Transparent,
        .76f to Color.Transparent,
        1f to Color(0x26EDF9F5),
    )
    // 1dp gradient reflective edge — this is the "no black border" replacement.
    val EdgeLight = Brush.linearGradient(
        0f to Color.White,
        .16f to Color.White.copy(alpha = .82f),
        .40f to Color.White.copy(alpha = .10f),
        .56f to Color.Transparent,
        .75f to Color.Transparent,
        1f to Color(0x8EF8FFFD),
    )

    val TextPrimary = Color(0xFF252928)
    val TextSecondary = Color(0xFF4D5551)
    val TextMuted = Color(0xFF58635D)
}

fun Modifier.spatialGlassSurface(
    shape: Shape = RoundedCornerShape(SpatialTokens.RadiusPanel),
    fill: Color = SpatialTokens.GlassSurface,
    opaque: Boolean = false,
): Modifier {
    if (opaque) return this.clip(shape).background(fill.copy(alpha = 1f))
    return this
        .shadow(2.dp, shape, clip = false, ambientColor = Color(0x2426312B), spotColor = Color(0x2A26312B))
        .clip(shape)
        .background(fill)
        .background(SpatialTokens.FaceLight)
        .border(width = 1.dp, brush = SpatialTokens.EdgeLight, shape = shape)
}
```

Why this satisfies the design redlines and the lint: no black/dark solid border (the edge is a white-to-transparent gradient brush), no opaque white slab in glass mode (fills carry alpha), single-layer surface (CE-001 flags "opaque solid window slab or redundant nested backgrounds"). Persona's alternative subtle hairline is `border(1.dp, Color(0x171A1C20), shape)` (~9% black) on `Color(0x8CFFFFFF)` — acceptable as a secondary card, but the WordSpace SPEC mandates the gradient edge language from the template. Concentric radii: window 32 → panel 22 → control 16 (outer radius = inner + inset).

For the volumetric container the template sets `enableMaterialBackground = false` and puts the same glass `Column` inside (comment CE-001: 2D content inside a transparent Volume always sits on a calibrated translucent backdrop).

### 7.3 Reduce-transparency switch (accessibility)

The complete template pattern to replicate:

```kotlin
// state holder
var opaqueSurfaces by mutableStateOf(false)
    private set

fun restoreAppearance(prefs: SharedPreferences) {
    opaqueSurfaces = prefs.getBoolean("opaqueSurfaces", false)
}
fun chooseOpaqueSurfaces(opaque: Boolean) {
    opaqueSurfaces = opaque
    appearance?.edit()?.putBoolean("opaqueSurfaces", opaque)?.apply()
}

// settings row
Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween) {
    Text("减少透明度", fontSize = 17.sp, color = SpatialTokens.TextPrimary)
    Switch(
        checked = controller.opaqueSurfaces,
        onCheckedChange = controller::chooseOpaqueSurfaces,
        modifier = Modifier.spatialHitTarget().semantics { contentDescription = "减少透明度" },
    )
}

// every surface + the Augment material flag react:
Modifier.spatialGlassSurface(shape = …, fill = …, opaque = controller.opaqueSurfaces)
Augment(…, enableMaterialBackground = !controller.opaqueSurfaces) { … }
```

Bonus system-aware solid mode from `netsight-mr/.../ui/ToolbarSurface.kt` `deviceNeedsSolidControls()`: treat low-RAM devices, `Settings.Secure.high_text_contrast_enabled`, Android 14+ `UiModeManager.contrast > 0`, or power-save mode as "needs opaque controls"; it registers `ContentObserver`/`BroadcastReceiver`/`ContrastChangeListener` and disposes them. Worth wiring into WordSpace's accessibility settings.

---

## 8. Haptics and audio cue helpers (template, ready to keep)

### 8.1 Haptics via `LocalHandControllerHaptic`

Exact imports (`spatial/SpatialHapticFeedback.kt`):

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pico.spatial.ui.platform.HandController
import com.pico.spatial.ui.platform.HandControllerHapticType
import com.pico.spatial.ui.platform.LocalHandControllerHaptic
import com.pico.spatial.ui.platform.SpatialHandControllerHaptic

@Composable
fun rememberSpatialHapticFeedback(): SpatialHapticFeedback {
    val platformHaptic = LocalHandControllerHaptic.current
    return remember(platformHaptic) { SpatialHapticFeedback(platformHaptic) }
}

class SpatialHapticFeedback(private val platformHaptic: SpatialHandControllerHaptic) {
    fun commitPinch() = pulse(level = 45, frequencyHz = 180, durationMs = 18, hand = HandController.Right)
    fun confirmSelection() = pulse(level = 32, frequencyHz = 220, durationMs = 14, hand = HandController.Right)
    fun destructiveConfirm() = pulse(level = 68, frequencyHz = 120, durationMs = 28, hand = HandController.Right)

    fun pulse(level: Int = 45, frequencyHz: Int = 180, durationMs: Int = 18,
              hand: HandController = HandController.Right) {
        val customType = HandControllerHapticType.custom(
            level = level.coerceIn(0, 100),
            frequency = frequencyHz.coerceIn(50, 500),
            duration = durationMs.coerceIn(5, 200),
        ).coerceToValidRange()
        try { platformHaptic.feedback(customType, hand) } catch (_: Throwable) { /* no-op off-device */ }
    }
}
```

Verified API: `SpatialHandControllerHaptic.feedback(HandControllerHapticType, HandController)`; `HandControllerHapticType.custom(level: Int, frequency: Int, duration: Int)` + `coerceToValidRange()`; preset companions `None/Hover/Press/Step`; `HandController.{Left, Right, Unknown}`. Call feedback **only on deliberate commits** (rating buttons, flip, import confirm, reset), never on hover.

### 8.2 System UI sound cues via `LocalAudioEffectPlayer`

```kotlin
import com.pico.spatial.ui.platform.LocalAudioEffectPlayer
import com.pico.spatial.ui.platform.SpatialAudioEffectPlayer
import com.pico.spatial.ui.platform.SpatialSoundEffect

@Composable
fun rememberSpatialAudioCuePlayer(): SpatialAudioCuePlayer {
    val uiAudioPlayer = LocalAudioEffectPlayer.current
    val cuePlayer = remember(uiAudioPlayer) { SpatialAudioCuePlayer(uiAudioPlayer).apply { preloadIfNeeded() } }
    DisposableEffect(cuePlayer) { onDispose { cuePlayer.release() } }
    return cuePlayer
}

class SpatialAudioCuePlayer(private val uiAudioPlayer: SpatialAudioEffectPlayer) {
    fun playCommitCue()     { preloadIfNeeded(); playSystemSafe(SpatialSoundEffect.StateSuccess) }
    fun playSelectionCue()  { playSystemSafe(SpatialSoundEffect.StateSelected) }
    fun playClickCue()      { playSystemSafe(SpatialSoundEffect.OpClick) }
    fun playCloseCue()      { playSystemSafe(SpatialSoundEffect.OpClose) }
    private fun playSystemSafe(effect: SpatialSoundEffect) {
        try { uiAudioPlayer.playSystem(effect) } catch (_: Throwable) { /* service unavailable */ }
    }
}
```

> 注记（r3 交互分诊 Q3/Q4）：WordSpace 已移除从未播放的 `spatial_commit_cue.wav` 预加载死代码（`AudioResource` 路径与资产一并删除）；评级音效按四档分级映射系统提示音（AGAIN→StateFailure、HARD→StateSelected、GOOD→StateSuccess、EASY→StateOn，见 `spatial/SpatialAudioCuePlayer.kt#gradeCueEffect`）。上文 WAV/AudioResource 片段仅作模板 API 参考；ObjectAudio 方位音接线列入 skipped，待真机轮按 C1 方案实施。

`SpatialSoundEffect` values (javap): `OpClick, OpClose, OpDragBegin, OpDragEnd, OpLongPress, OpDragScale, StateSelected, StateUnselected, StateOn, StateOff, StateSuccess, StateFailure`. The template also demonstrates loading a bundled spatial WAV through the Core ECS API (`com.pico.spatial.core.ecs.resource.AudioResource.load(name, "audio/spatial_commit_cue.wav", LoadType.FROM_ASSETS, AudioResourceConfig(mixerGroupID = "ui_cues", ambisonicsType = AmbisonicsType.NONE, randomStart = false, loopEnable = false))`, asset is 16-bit mono 48 kHz PCM) and closing it in `onDispose`; this is optional for WordSpace.

**WordSpace pronunciation uses Android system TTS** (`android.speech.tts.TextToSpeech`, offline voices, `Locale.US` for English words / Chinese for meanings) — standard Android API, no PICO dependency and no audio asset needed; keep the `SpatialAudioCuePlayer` system cues for UI feedback only. Initialize `TextToSpeech` with the application context and shut it down in a lifecycle/dispose path; do not call it from composition.

---

## 9. Resources: launcher icon, 3D icon arrays, strings, assets

### 9.1 Launcher + 3D spatial icon (already present in the template)

- `app/src/main/res/mipmap-xxxhdpi/ic_spatial_launcher.png` — 1024×1024 launcher icon referenced by `android:icon`/`android:roundIcon`. For the release build add the usual mipmap density set (or keep the single xxxhdpi PNG; it is what the template ships).
- `app/src/main/res/values/drawables_3d.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <array name="icon_3d_list">
        <item>@drawable/icon_3d_layer_2</item>
        <item>@drawable/icon_3d_layer_1</item>
        <item>@drawable/icon_3d_layer_0</item>
    </array>
    <array name="icon_sdf_list">
        <item>@drawable/icon_3d_sdf_2</item>
        <item>@drawable/icon_3d_sdf_1</item>
        <item>@drawable/icon_3d_sdf_0</item>
    </array>
</resources>
```

- Six 1024×1024 PNGs in `app/src/main/res/drawable/`: `icon_3d_layer_0/1/2.png` (three parallax layers, array order layer_2 → layer_1 → layer_0 as in the template) and `icon_3d_sdf_0/1/2.png` (SDF depth masks). The manifest meta-data `icon.3d.list` / `icon.sdf.list` wire them to PICO's spatial launcher. Lint `SP-PXRC-R1001` enforces the 1024×1024/opacity redline; replace these with WordSpace branding art at the same spec (keep filenames or update the arrays).
- `androidResources.noCompress += [".bundle", ".glb", ".ktx", ".usdz"]` and `packaging.jniLibs.useLegacyPackaging = false` are required for the native 16 KB alignment checks (`SP-ANDROID-002`, `SP-ELF-16K`); the PICO AARs already ship aligned `arm64-v8a` `.so`.

### 9.2 Strings and locales

- `res/values/strings.xml` — default (Simplified Chinese; template `app_name` = `空间练习`, WordSpace must become `空间单词卡`).
- `res/values-zh-rCN/strings.xml` — identical Simplified Chinese.
- `res/values-en/strings.xml` — English (`app_name` = `Spatial practice` in the template → e.g. `WordSpace`).
- `android:supportsRtl="true"` and the activity `configChanges` include `layoutDirection`/`locale` (persona adds `locale|layoutDirection`).
- With `android.nonTransitiveRClass=true`, references are `io.github.boulea7.wordspace.R`.

### 9.3 Assets and data

- `app/src/main/assets/audio/spatial_commit_cue.wav` exists (UI cue). WordSpace deck data (ECDICT-derived JSON in `third_party/ECDICT`, built by `tools/build_decks.py`) should ship under `app/src/main/assets/` (e.g. `assets/decks/*.json`) and be read via `AssetManager` + `org.json`; user data goes to `filesDir` with atomic writes (`*.tmp` → `renameTo`).

---

## 10. i18n approach in the template (and the resource-based alternative)

The template uses **two complementary layers**:

1. **Android resources** for system-facing strings (launcher label, and the unused-in-Compose `strings.xml` keys) with `values/` (zh default), `values-zh-rCN/`, `values-en/`.
2. **Runtime in-Compose bilingual copy** for all UI text, because the product default is Simplified Chinese with a live English toggle and the deck content itself is bilingual. `i18n/StarterStrings.kt` defines:

```kotlin
enum class StarterLocale { ZH_CN, EN_US }

data class StarterCopy(
    val tabLabels: Map<SpatialRoute, String>,
    val headings: Map<SpatialRoute, String>,
    // …plain strings…
    val inspectorMetrics: (commits: Int, cues: Int, audioLoaded: Boolean) -> String,  // parameterized copy as lambdas
    val statusCommitted: (count: Int) -> String,
    // …
)

object StarterStrings {
    private val zhCn = StarterCopy(/* …Simplified Chinese… */)
    private val enUs = StarterCopy(/* …English… */)
    fun forLocale(locale: StarterLocale): StarterCopy = when (locale) {
        StarterLocale.ZH_CN -> zhCn
        StarterLocale.EN_US -> enUs
    }
}
```

The controller holds `var locale by mutableStateOf(StarterLocale.ZH_CN)` (default **zh-CN**) and `val copy get() = StarterStrings.forLocale(locale)`; the toggle button label shows the *other* language (`copy.ornamentLangToggle` is `"English"` in zh mode and `"中文"` in en mode). Because `locale` is Compose state, every window recomposes instantly with no Activity recreation. Parameterized strings use lambdas (e.g. `"计数  $commits\n…"`). This is the recommended approach for WordSpace: one `WordSpaceCopy` data class with `zh`/`en` instances covering chrome, and deck fields (`word`, `ipa`, `meaningZh`, `exampleEn`, `exampleZh`) carried by the data model itself.

Alternative resource-context switching used by persona (`i18n/SpatialLocale.kt` + `LaunchActivity.attachBaseContext`): persist a tag in SharedPreferences, then

```kotlin
override fun attachBaseContext(newBase: Context) {
    super.attachBaseContext(SpatialLocale.wrapContext(newBase)) // Configuration.setLocale + createConfigurationContext
}
```

so `androidx.compose.ui.res.stringResource(R.string.…)` resolves the chosen language. Use this only if you move UI copy into `strings.xml`; the template's Kotlin-copy approach is simpler for this app and already proven across both windows.

RTL: read `LocalLayoutDirection.current`; the template mirrors the TabBar `followViewpoints` set for RTL (`ViewPoint.Right` becomes the leading follow point). Chinese/English are LTR, but keeping the RTL path correct costs nothing and satisfies `supportsRtl`.

---

## 11. APIs that do NOT exist / pitfalls (read before writing code)

1. **No `androidx.compose.material3.*`** (not in the offline cache, not resolved). Do not write `import androidx.compose.material3.Text/Button/…`. Use `com.pico.spatial.ui.design.Text/Button/…`. The cached `androidx.compose.material` (Material 2, `material-icons-core`, `material-ripple`) belongs to other projects and is **not** a dependency of `wordspace-xr`; don't add it.
2. **The four excluded aggregates must stay excluded**: `androidx.compose.ui:ui`, `ui-graphics`, `ui-text`, `androidx.compose.foundation:foundation`. Their classes are provided by the PICO forks `com.pico.spatial.ui:ui-android:2.2.3`, `ui-graphics-android:2.2.3`, `ui-text-android:2.2.3`, `com.pico.spatial.ui.foundation:foundation-android:2.2.3` (same `androidx.compose.*` package names). Adding upstream Compose BOM / material3 / `ui-tooling` as implementation can reintroduce the excluded modules or duplicate classes. `ui-tooling` artifacts are cached but unnecessary; if you want Compose preview tooling, treat it as debug-only and verify the build.
3. **Version mix is intentional**: PICO fork artifacts are versioned `2.2.3`; the granular upstream Compose modules they depend on are `1.10.4`; Kotlin is `2.1.20`. Do not "align" these by adding a Compose BOM — the PICO POMs + the exclusion block produce the working graph (verified by `:app:dependencies` and a successful compile).
4. **Compose compiler is the Kotlin plugin** (`org.jetbrains.kotlin.plugin.compose`). With Kotlin 2.1.20 there is no `composeOptions.kotlinCompilerExtensionVersion`; adding it is a no-op/error-prone.
5. **No Room / kapt / ksp / kotlinx-serialization plugin** (project rule + offline cache policy). Persistence: `org.json` (cached) + `SharedPreferences` + atomic file writes. (`kotlinx-serialization-core` appears transitively in the dependency graph via androidx, but there is no compiler plugin and you should not use it for the data layer.)
6. **`PicoIcons` has only `Filled` and `Outlined` vector sets** with the per-icon extension imports; there is no `Close`/`X` icon. Icon usage needs both `import com.pico.spatial.ui.design.icons.PicoIcons` and `import com.pico.spatial.ui.design.icons.filled.<Name>` (or `…outlined.<Name>`); forgetting the per-icon import makes `PicoIcons.Filled.Grid` unresolved.
7. **`LocalContentColor` / theme locals are PICO's** (`com.pico.spatial.ui.design.LocalContentColor`, `com.pico.spatial.ui.design.defaultColorScheme`), not Material3's.
8. **Declaring a `WindowContainer(id=…)` does not open it.** The template's volumetric container is declared but never opened; you must call `LocalSpatialNavigator.current.openWindowContainer(id, tag, bundle)` (composition) or `Context.openWindowContainer(…)` (outside composition). The template's actually-working second surface is the conditional `Subwindow`.
9. **The activity metadata id (`pico.spatial.windowcontainer.id=MainPlanarWindow`) names the default container of `LaunchActivity`; it is unrelated to DSL `WindowContainer` ids.** Don't try to open the default container by that id via navigator.
10. **`SpatialLaunchActivity` is a `FragmentActivity` subclass** (via `SpatialStubActivity`); register back handling with `OnBackInvokedDispatcher` + `android:enableOnBackInvokedCallback="true"`. The old `onBackPressed()` override is not the path.
11. **Haptics/audio locals are CompositionLocals provided by the PICO runtime** (`LocalHandControllerHaptic`, `LocalAudioEffectPlayer`, `LocalControllerHapticConfiguration`); outside the headset/runtime the platform implementations may be invalid/no-op — the template wraps every call in `try/catch` and remembers helpers with `DisposableEffect` release. Keep that defensive style so unit/preview and 30-minute stability runs don't crash.
12. **Never call device commands** (`adb install`, `am start`, `screencap`, …) — the headset is in use by the user. Verification here is compile + lint + code inspection; on-device validation is the user's step (README says the same).
13. **Gradle must run offline with the prescribed JDK 21 / Android SDK env.** A plain `./gradlew` without `JAVA_HOME` pointing at temurin-21 may pick a wrong JDK; network resolution is not available/reliable in this workflow.
14. **Glass must not use black borders or opaque white slabs.** Use the gradient `EdgeLight` brush / alpha fills (§7.2); the lint (`CE-001`, `CE-005`, `CE-014`, `SP-ERG-*`) and the SPEC's design review will flag violations.
15. **Don't add the Sense/Tracking permission flow unless you use tracking APIs.** The look+pinch + Compose click path works with only the `vr.headtracking` uses-feature (`required="false"`) and the experimental-api metadata.
16. **Package rename is more than `applicationId`**: update `namespace`, move sources, rewrite `package`/`import` for the app's own classes, and update `app_name`; the manifest's relative activity/application names follow the namespace. PICO metadata and SDK imports stay as documented.
17. **`Text` ambiguity**: within a file that imports both `com.pico.spatial.ui.design.Text` and any other `Text`, use the PICO one explicitly (the template imports only the PICO `Text`). There is no Compose Material `Text` available anyway.
18. **Stability for the 30-minute run**: release `AudioResource`/TTS in `onDispose`/lifecycle; avoid creating controllers per recomposition (use `remember`/singleton); don't leak `Context` (use `applicationContext` in singletons); keep scroll lists bounded and use `LazyColumn`? — note: `androidx.compose.foundation.lazy.LazyColumn` is part of the forked foundation (the fork contains the full foundation), but the template uses plain `Column + verticalScroll` for short pages; for long deck lists prefer `LazyColumn`/`LazyRow` from `androidx.compose.foundation.lazy` (same fork, available) with bounded height.

---

## 12. Minimal compiling example screen

The following is a complete, self-contained spatial screen + app graph. It was written to the product package `io.github.boulea7.wordspace`, placed temporarily under `app/src/main/kotlin/io/github/boulea7/wordspace/`, and compiled with `:app:compileDebugKotlin` (BUILD SUCCESSFUL) against this project's classpath; the temporary file was then removed. It uses only APIs documented above and the same glass/hit-target idioms as the template.

```kotlin
package io.github.boulea7.wordspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope

private val GlassFill = Color(0xF4FEFEFD)
private val InkPrimary = Color(0xFF252928)
private val InkSecondary = Color(0xFF4D5551)
private val AccentSurface = Color(0xFF303C37)
private val AccentInk = Color(0xFFF9FAF8)
private val EdgeLight = Brush.linearGradient(
    0f to Color.White,
    0.16f to Color.White.copy(alpha = 0.82f),
    0.40f to Color.White.copy(alpha = 0.10f),
    1f to Color(0x8EF8FFFD),
)

@Composable
fun MinimalWordCardScreen() {
    var flipped by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(32.dp)

    Box(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(GlassFill)
                .border(width = 1.dp, brush = EdgeLight, shape = shape)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = if (flipped) "苹果" else "apple",
                fontSize = 34.sp,
                fontWeight = FontWeight.SemiBold,
                color = InkPrimary,
            )
            Text(
                text = if (flipped) "/ˈæpəl/  n. 苹果" else "Look at the card and pinch to flip.",
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                color = InkSecondary,
            )
            Button(
                onClick = { flipped = !flipped },
                modifier = Modifier.sizeIn(minWidth = 60.dp, minHeight = 60.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentSurface,
                    contentColor = AccentInk,
                ),
            ) {
                Text(
                    text = if (flipped) "Show word" else "Flip card",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

fun minimalWordSpaceApp(scope: SpatialAppScope) = with(scope) {
    DefaultWindowContainer {
        PicoTheme {
            MinimalWordCardScreen()
        }
    }
}
```

Wire it with the §2 Application/Activity/Manifest (change the Application body to `launch(::minimalWordSpaceApp)` and register `.platform.WordSpaceApplication` + `.platform.LaunchActivity` as in §2.3). For the real app, replace `MinimalWordCardScreen` with the deck-driven card and add the stats `WindowContainer` from §3.2.

### Quick verification loop for new code

```sh
cd ~/Developer/Personal/wordspace-xr
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
./gradlew --offline :app:compileDebugKotlin 2>&1 | tail -60
node ~/Developer/Personal/pico-space-pro-kit/tools/spatial-lint/cli.mjs --strict .
```

---

## 13. Evidence index (files inspected)

- Template (authoritative patterns): `app/src/main/kotlin/com/example/spacepro/` — `Main.kt` (app graph, TabBar, Augment, Subwindow, all screens), `platform/SpatialApplication.kt`, `platform/LaunchActivity.kt`, `state/SpatialStarterController.kt` (shared state + back routing + appearance prefs), `tokens/SpatialTokens.kt` (glass/hit/type tokens), `spatial/SpatialHapticFeedback.kt`, `spatial/SpatialAudioCuePlayer.kt`, `i18n/StarterStrings.kt`; `app/src/main/AndroidManifest.xml`; `app/src/main/res/values/drawables_3d.xml`; `res/values{,-en,-zh-rCN}/strings.xml`; `app/build.gradle.kts`; `gradle/libs.versions.toml`.
- SDK artifacts: `~/.gradle/caches/modules-2/files-2.1/com.pico.spatial.ui/{design,platform,foundation}/6.3.4/*/*.aar`, `…/com.pico.spatial.ui/ui-android/2.2.3/*/ui.aar`, `…/com.pico.spatial.ui.foundation/foundation-android/2.2.3/*/foundation.aar`, `…/com.pico.spatial.ui/ui-{text,graphics}-android/2.2.3/*/*.aar`, `com.pico.spatial.core/core/6.3.4`, `com.pico.spatial.sense/sense/6.3.4`, `com.pico.spatial.tracking/tracking/6.3.4`, `com.pico.spatial.foundation/foundation/6.3.4`, `com.pico.spatial/bom/6.3.4/bom-6.3.4.pom`; resolved graph saved during analysis at `/tmp/pico-api-notes/deps.txt` (temporary analysis dir, not part of the repo).
- Working apps (read-only): `~/Developer/Personal/gazedrop-xr/android/app/src/main/kotlin/dev/gazedrop/xr/` (`GazeDropSpatialApp.kt`, `ui/GazeDropHudScreen.kt`, `ui/GazeDropCapsuleInspectorWindow.kt`, `platform/GazeDropApplication.kt`); `~/Developer/Personal/holovoice-xr/android/app/src/main/kotlin/dev/holovoice/xr/HoloVoiceSpatialApp.kt`; `~/Developer/Personal/netsight-mr/android/app/src/main/kotlin/dev/netsight/mr/` (`NetSightApp.kt`, `ui/NetSightHudScreen.kt`, `ui/ToolbarSurface.kt`, `ui/VideoStreamWindowScreen.kt`, `platform/SpatialApplication.kt`); `~/persona/android/spacepro/src/main/kotlin/persona/spacepro/` (`Main.kt`, `platform/PersonaSpatialApplication.kt`, `platform/LaunchActivity.kt`, `hooks/PicoOsHooks.kt`, `ui/SpatialThemeTokens.kt`, `ui/MainCockpitWindow.kt`, `i18n/SpatialLocale.kt`, manifest).
- Lint: `~/Developer/Personal/pico-space-pro-kit/tools/spatial-lint/cli.mjs` (`--list-rules` catalog CE-001…CE-016 / SP-*).
