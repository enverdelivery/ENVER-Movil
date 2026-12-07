// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    // FCM: plugin solo se aplica en :app si existe google-services.json
    // (sin el archivo el plugin rompe el build; ver app/build.gradle.kts).
    alias(libs.plugins.google.services) apply false
}