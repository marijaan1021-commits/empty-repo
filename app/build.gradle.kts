// Root build file.
//
// The plugins are declared here with "apply false" so that the versions are
// defined exactly once for the whole project, while the actual plugin
// application happens in app/build.gradle.kts.
//
// Pinned versions (see TASK_02.md for the verification of these):
//   AGP    8.9.1
//   Kotlin 2.0.21

plugins {
    id("com.android.application") version "8.9.1" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
}
