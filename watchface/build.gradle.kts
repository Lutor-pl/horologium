/*
 * Horologium – Zifferblatt (Watch Face Format, ohne Code)
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
plugins {
    id("com.android.application")
}
apply(from = rootProject.file("signing.gradle.kts"))

android {
    namespace = "com.lutor.horologium.watchface"
    compileSdk = 36
    defaultConfig {
        // Eigenes Paket: Zifferblätter im Watch Face Format sind reine Ressourcen-Pakete
        applicationId = "com.lutor.horologium.watchface"
        minSdk = 34          // Watch Face Format 2 ab Wear OS 5
        targetSdk = 36
        versionCode = (extra["autoVersionCode"] as Int) * 10 + 2
        versionName = "1.0." + (extra["autoVersionCode"] as Int)
    }
    // Kein Code im Paket (Watch Face Format verlangt reine Ressourcen)
    buildFeatures { buildConfig = false }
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
            isMinifyEnabled = false
            val rel = signingConfigs.getByName("release")
            if (rel.storeFile != null) signingConfig = rel
        }
    }
}
