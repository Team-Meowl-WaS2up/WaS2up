// Standalone build so the pure-Kotlin recommendation module can be developed and tested
// without the Android project. Once android/settings.gradle.kts exists, add
// `include(":recommendation")` there; this file is then ignored by Gradle.
rootProject.name = "recommendation"

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
    plugins {
        kotlin("jvm") version "2.2.10"
        kotlin("plugin.serialization") version "2.2.10"
    }
}
dependencyResolutionManagement {
    repositories { mavenCentral() }
}
