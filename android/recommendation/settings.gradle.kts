// Standalone build so the pure-Kotlin recommendation module can be developed and tested
// without the Android project. Once android/settings.gradle.kts exists, add
// `include(":recommendation")` there; this file is then ignored by Gradle.
rootProject.name = "recommendation"

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}
dependencyResolutionManagement {
    repositories { mavenCentral() }
}
