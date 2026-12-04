plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.taynotfound.abyssal"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.taynotfound.abyssal"
        minSdk = 26 // Android 8
        targetSdk = 35
        // Jeder CI-Lauf bekommt eine höhere Versionsnummer, damit Updates über die alte App installiert werden.
        val run = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()
        versionCode = 100 + (run ?: 0)
        versionName = "0.3.0-alpha" + (run?.let { ".$it" } ?: "-dev")
    }

    // Fester Alpha-Schlüssel im Repo: jede gebaute APK hat dieselbe Signatur, Updates klappen ohne Neuinstallation.
    // (Für eine Store-Veröffentlichung später durch einen geheimen Schlüssel ersetzen.)
    signingConfigs {
        create("alpha") {
            storeFile = file("signing/abyssal-alpha.jks")
            storePassword = "abyssal-alpha"
            keyAlias = "abyssal"
            keyPassword = "abyssal-alpha"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("alpha")
        }
        debug {
            signingConfig = signingConfigs.getByName("alpha")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(project(":core"))
}
