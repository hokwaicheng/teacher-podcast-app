plugins {
    alias(libs.plugins.android.application) apply false
    // Puts Kotlin on the build classpath for AGP 9 built-in Kotlin
    // without applying the legacy kotlin-android plugin.
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.roborazzi) apply false
}
