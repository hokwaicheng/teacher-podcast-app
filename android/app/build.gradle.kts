import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.roborazzi)
}

// Permanent release signing key lives outside the repo
// (podcast-app/signing/, never committed). CI has no keystore and
// falls back to debug signing with a warning.
val signingPropsFile = rootProject.file("../signing/keystore.properties")
val signingProps = Properties().apply {
    if (signingPropsFile.exists()) signingPropsFile.inputStream().use { load(it) }
}
val hasReleaseSigning = signingPropsFile.exists() &&
    rootProject.file("../signing/${signingProps.getProperty("storeFile")}").exists()
if (!hasReleaseSigning) {
    logger.warn("WARNING: signing/keystore.properties not found, release build falls back to debug signing (not installable over the formal-signed app).")
}

android {
    namespace = "com.hokwaicheng.teacherpodcast"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "com.hokwaicheng.teacherpodcast"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 45
        versionName = "0.3.41"
        // Slim build: teacher's vivo X100S is arm64-v8a only.
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file("../signing/${signingProps.getProperty("storeFile")}")
                storePassword = signingProps.getProperty("storePassword")
                keyAlias = signingProps.getProperty("keyAlias")
                keyPassword = signingProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    // Playback: ExoPlayer + MediaSession foreground service (screen-off,
    // lock-screen / notification / headset controls).
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    // Local cache: shows, episodes, per-episode progress.
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    // Cover art loading/cache. RSS fetching itself uses HttpURLConnection
    // from the standard library (ponytail: no extra HTTP dependency).
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    // YouTube PO token: NewPipeExtractor + BotGuard WebView (GPL-3.0).
    implementation(libs.newpipe.extractor)
    implementation(libs.rxjava)
    implementation(libs.rxandroid)
    implementation(libs.androidx.webkit)
    implementation(libs.nanojson)
    // Screenshot tests only (Roborazzi): render the four tabs in CI
    // for UI review. Never ships in the APK.
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.core)
}
