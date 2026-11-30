/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}
apply(from = rootProject.file("signing.gradle.kts"))

android {
    namespace = "com.lutor.horologium.wear"
    compileSdk = 36

    androidResources {
        // Nur die unterstützten Sprachen ins Paket – spart Platz und hält Systemtexte einheitlich.
        localeFilters += listOf("de", "en", "pl", "fr", "es", "it", "tr")
    }
    defaultConfig {
        // Gleicher Paketname für Handy und Watch – Voraussetzung für die Synchronisierung.
        applicationId = "com.lutor.horologium"
        minSdk = 30
        targetSdk = 36
        // Play verlangt eindeutige Versionscodes: Handy endet auf 0, Watch auf 1
        versionCode = (extra["autoVersionCode"] as Int) * 10 + 1
        versionName = "1.0." + (extra["autoVersionCode"] as Int)
    }

    signingConfigs {
        create("release") {
            val f = extra["signStoreFile"] as String?
            if (f != null) {
                storeFile = rootProject.file(f)
                storePassword = extra["signStorePassword"] as String?
                keyAlias = extra["signKeyAlias"] as String?
                keyPassword = extra["signKeyPassword"] as String?
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val rel = signingConfigs.getByName("release")
            if (rel.storeFile != null) signingConfig = rel
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    implementation(project(":shared"))
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation(platform("androidx.compose:compose-bom:2025.09.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.wear.compose:compose-material3:1.5.6")
    implementation("androidx.wear.compose:compose-foundation:1.5.6")
    implementation("androidx.wear.compose:compose-navigation:1.5.6")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.wear:wear:1.3.0")
    implementation("androidx.wear.tiles:tiles:1.5.0")
    implementation("androidx.wear.protolayout:protolayout:1.3.0")
    implementation("androidx.wear.protolayout:protolayout-expression:1.3.0")
    implementation("androidx.wear.watchface:watchface-complications-data-source-ktx:1.2.1")
    implementation("com.google.guava:guava:33.4.8-android")
    implementation("androidx.concurrent:concurrent-futures-ktx:1.2.0")
}
