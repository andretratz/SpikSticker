plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.spiksticker.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.spiksticker.app"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        // Endereço do servidor do catálogo. Vazio = usa só a cópia embutida (assets/catalog.json).
        // Para testar com o backend no emulador, use "http://10.0.2.2:8000".
        buildConfigField("String", "CATALOG_URL", "\"\"")
    }

    // Duas versões do app, cada uma com a sua pasta em app/src/:
    //   semAnuncios: sem anúncios, uso não comercial, todas as fontes liberadas.
    //   comAnuncios: com AdMob, uso comercial, fontes filtradas (ver core/SourcePolicy).
    flavorDimensions += "monetizacao"
    productFlavors {
        create("semAnuncios") {
            dimension = "monetizacao"
            buildConfigField("boolean", "COMMERCIAL_USE", "false")
        }
        create("comAnuncios") {
            dimension = "monetizacao"
            applicationIdSuffix = ".ads"
            versionNameSuffix = "-ads"
            buildConfigField("boolean", "COMMERCIAL_USE", "true")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":core"))

    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation(platform("androidx.compose:compose-bom:2025.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.compose.ui:ui-tooling-preview")

    implementation("androidx.media3:media3-transformer:1.8.0")
    implementation("androidx.media3:media3-effect:1.8.0")
    implementation("androidx.media3:media3-common:1.8.0")
    implementation("androidx.media3:media3-exoplayer:1.8.0")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")

    // Só a versão com anúncios leva o SDK do AdMob.
    "comAnunciosImplementation"("com.google.android.gms:play-services-ads:24.7.0")
}
