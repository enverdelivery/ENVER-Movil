import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

/** MAPS_API_KEY eliminado: el mapa usa MapLibre + OpenFreeMap (sin clave). */

android {
    namespace = "com.uttt.enverdelivery.app"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.uttt.enverdelivery.app"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        // NOTA: se eliminó el bloque `debug` con buildConfigField DEV_TEST_*:
        // el acceso de prueba/bypass fue retirado; no existe ninguna llave
        // alternativa de autenticación (sólo la API real).
        release {
            optimization {
                // FT-09 T-F1: se intentó enable=true → assembleRelease falla:
                // "Cannot use optimization.enable=true without setting
                // android.r8.gradual.support flag". Agregar ese flag requiere
                // gradle.properties (prohibido sin autorización) → se revierte
                // y queda como deuda pendiente (ver DEVSECOPS_AUDIT §deuda).
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    // MapLibre Native (OpenGL ES) + OpenFreeMap Liberty: sin Google Maps,
    // sin MAPS_API_KEY, sin play-services-maps. Autorización: encargo 2026-12-04.
    implementation(libs.maplibre.android)
    implementation(libs.play.services.location)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    // FCM (push real): BOM sin versión propia; firebase-messaging solo.
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

// google-services.json define project_id/api_key de Firebase. Sin él, el plugin
// google-services FALLA el build → solo se aplica si el archivo existe.
// El propietario debe colocar su google-services.json en app/ (gitignored).
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}
