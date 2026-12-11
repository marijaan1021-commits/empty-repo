// The application module: the IME itself.
//
// Deliberately dependency-free. Everything this prototype needs comes from
// the Android framework (android.inputmethodservice.InputMethodService), so
// there are no third-party libraries to resolve, which keeps the build fast
// and the behaviour predictable.

import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Release signing.
//
// The keystore and its passwords are NEVER committed (see .gitignore).
// `key.properties` lives next to this file and points at the keystore.
//
// If key.properties is absent the release build still works - it just falls
// back to the debug key, which is fine for local testing but means the app
// cannot be updated in place on a phone if the debug key ever changes.
val keystoreProperties = Properties()
val keystorePropertiesFile = rootProject.file("key.properties")
val hasReleaseKeystore = keystorePropertiesFile.exists()
if (hasReleaseKeystore) {
    keystorePropertiesFile.inputStream().use { keystoreProperties.load(it) }
}

android {
    namespace = "com.devkeyboard.prototype"
    compileSdk = 34

    // Build tools: AGP 8.9.1 has a hard minimum of 35.0.0 and ignores any
    // lower value, so the version is deliberately NOT pinned here and AGP's
    // own supported default is used instead (Task 04).

    defaultConfig {
        applicationId = "com.devkeyboard.prototype"
        minSdk = 23
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = file(keystoreProperties["storeFile"] as String)
                storePassword = keystoreProperties["storePassword"] as String
                keyAlias = keystoreProperties["keyAlias"] as String
                keyPassword = keystoreProperties["keyPassword"] as String
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = false
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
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
    // No dependencies on purpose: the Android framework provides everything.
}
