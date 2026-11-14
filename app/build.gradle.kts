import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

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

        // CONFIGURACIÓN DE LA CLAVE DE GOOGLE MAPS:
        // Añadir en el archivo raíz `gradle.properties` la línea
        //   MAPS_API_KEY=<clave del proyecto de Google Cloud>
        // Sin clave, el mapa se renderiza vacío en destino.
        manifestPlaceholders["MAPS_API_KEY"] =
            (project.findProperty("MAPS_API_KEY") as String?) ?: ""

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // ACCESO DE PRUEBA (sólo variante debug): valores tomados de
            // local.properties (NO versionado). Si faltan, quedan vacíos y el
            // acceso de prueba queda inactivo. Release NO define estos campos.
            val localProps = Properties().apply {
                val f = rootProject.file("local.properties")
                if (f.exists()) f.inputStream().use { load(it) }
            }
            buildConfigField(
                "String",
                "DEV_TEST_EMAIL",
                "\"${localProps.getProperty("DEV_TEST_EMAIL") ?: ""}\""
            )
            buildConfigField(
                "String",
                "DEV_TEST_PASSWORD",
                "\"${localProps.getProperty("DEV_TEST_PASSWORD") ?: ""}\""
            )
        }
        release {
            optimization {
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
    implementation(libs.maps.compose)
    implementation(libs.play.services.maps)
    implementation(libs.play.services.location)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}