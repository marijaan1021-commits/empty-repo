// The observer module: a throwaway diagnostic app.
//
// PURPOSE (TASK 17 experiment):
//   Determine whether the metaState that the IME puts into a KeyEvent
//   actually arrives at the focused application. The browser experiments
//   (Firefox / Chromium WebView) could not answer this because both
//   browsers rewrite the event before it reaches the DOM.
//
//   The observer is a plain Activity with a single EditText. Its
//   dispatchKeyEvent() logs the raw KeyEvent it receives - action,
//   keyCode, metaState, scanCode, source, deviceId - to logcat under
//   the tag "KeyObserver".
//
//   It is a SEPARATE Gradle module and a SEPARATE package so it can
//   never interfere with the production IME in ":app".
//
// It is deliberately dependency-free (framework only) for the same
// reason as ":app": fast, predictable builds.

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.devkeyboard.observer"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.devkeyboard.observer"
        minSdk = 23
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = false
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
    // No dependencies on purpose.
}
