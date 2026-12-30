plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "de.taymaerz.abyssal"
    compileSdk = 35

    defaultConfig {
        applicationId = "de.taymaerz.abyssal"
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

    // BuildConfig.VERSION_CODE braucht die Update-Prüfung zum Vergleichen.
    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    // Robolectric braucht die Assets (Schriften) und Ressourcen der App.
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Testklassen laufen auf mehreren Kernen nebeneinander.
        unitTests.all { it.maxParallelForks = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(1, 3) }
    }
}

dependencies {
    implementation(project(":core"))

    // Bildschirmfotos ohne Gerät: Robolectric rendert mit nativer Grafik in echte Bitmaps.
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
}
