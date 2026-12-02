import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.google.services)
    alias(libs.plugins.androidx.room)
}

/*
 * API key de Maps SDK for Android (HU-20 CA-08). Nunca va en el repositorio:
 * se lee de local.properties (MAPS_API_KEY=...) o de la propiedad de Gradle
 * MAPS_API_KEY. Sin clave la app funciona igual y solo oculta el mapa.
 */
val mapsApiKey: String = providers.gradleProperty("MAPS_API_KEY").orNull
    ?: rootProject.file("local.properties").takeIf { it.exists() }?.let { archivo ->
        Properties().apply { archivo.inputStream().use { load(it) } }.getProperty("MAPS_API_KEY")
    }
    ?: ""

android {
    namespace = "pe.modaviva.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "pe.modaviva.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        buildConfigField("String", "WEB_CLIENT_ID", "\"241088547256-feld1vipjma1170gn7ttnn6ebe6ch0k3.apps.googleusercontent.com\"")
        manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey
        buildConfigField("boolean", "MAPA_HABILITADO", mapsApiKey.isNotBlank().toString())

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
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

// Room guarda en app/schemas/ el esquema de cada versión de la base local. Se
// versiona en git: las migraciones y sus pruebas se escriben contra esos
// archivos (ver data/local/Migraciones.kt).
room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    constraints {
        // room-testing (MigracionesTest) se compiló con kotlinx-serialization
        // 1.8; Firebase trae la 1.7.3 y las pruebas en el teléfono fallaban con
        // AbstractMethodError. La 1.8 es compatible con lo que usa la app.
        implementation("org.jetbrains.kotlinx:kotlinx-serialization-core:1.8.1")
    }

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.text.google.fonts)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    // HU-12 CA-04: la prueba virtual sigue generándose aunque el cliente salga de la pantalla.
    implementation(libs.androidx.work.runtime.ktx)
    // HU-06 CA-05: resultados de búsqueda en páginas de 20 con Paging 3.
    implementation(libs.androidx.paging.runtime)
    implementation(libs.androidx.paging.compose)
    // HU-06: búsquedas recientes guardadas en el teléfono.
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.android)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.functions)
    implementation(libs.firebase.config)
    implementation(libs.firebase.storage)
    implementation(libs.firebase.messaging)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.pose.detection)
    implementation(libs.vico.compose.m3)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation(libs.play.services.location)
    implementation(libs.maps.compose)
    ksp(libs.hilt.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.room.testing)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}