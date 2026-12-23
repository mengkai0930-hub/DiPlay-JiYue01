plugins {
    id("com.android.library")
    alias(libs.plugins.kotlin.compose)
}

// The Jiyue fork's own public GitHub release channel. Empty means the build can show the manual
// update UI but cannot check anything until a channel is supplied once with -PupdateRepo=owner/repo.
val updateRepo = providers.gradleProperty("updateRepo")
    .orElse(providers.environmentVariable("DIPLAY_UPDATE_REPO"))
    .getOrElse("")
    .trim()
require(updateRepo.isEmpty() || Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$").matches(updateRepo)) {
    "updateRepo must be owner/repo (letters, digits, dot, dash, underscore), got: $updateRepo"
}

android {
    namespace = "com.shilapi.xcertplay.host"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 24
        buildConfigField("String", "UPDATE_REPO", "\"$updateRepo\"")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        // The UI suite covers several SDKs and locale-specific resource sandboxes. 1g sat right at the
        // ceiling: adding one more Robolectric class pushed a full run into OutOfMemoryError in
        // unrelated tests, on CI and locally both, which is what BydSettingsDecoyTest measured.
        unitTests.all { it.maxHeapSize = "2g" }
    }
}

dependencies {
    api(project(":shared"))
    // Official Simo Companion SDK adaptation kit 1.2.1, supplied by the SimoUniverse author.
    // Adapter-only integration: no Playback claims and no bundled Host classes.
    implementation(files("libs/simo-companion-sdk-1.2.1.aar"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.ui)
    implementation(libs.zxing.core)
    testImplementation(libs.junit)
    testImplementation("org.robolectric:robolectric:4.17")
    testImplementation("org.mockito:mockito-core:5.20.0")
    testImplementation(libs.jmdns)
}
