// Root settings file for the "Developer Keyboard Prototype" project.
//
// The project root is /workspaces/empty-repo/app/ and it contains exactly one
// module, ":app" (the IME application itself).
//
// Versions are pinned by the plugins DSL in build.gradle.kts:
//   - Android Gradle Plugin 8.9.1
//   - Kotlin Gradle Plugin  2.0.21
// The Gradle wrapper pins the Gradle version to 8.12.

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "DeveloperKeyboard"

include(":app")

// The observer is a throwaway diagnostic app for TASK 17 - it only logs
// the raw KeyEvents that reach a focused window. It is a separate module
// so it can never interfere with the production IME in ":app".
include(":observer")
