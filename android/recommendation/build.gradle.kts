plugins {
    // 버전은 단독 빌드면 이 모듈의 settings.gradle.kts, 앱에 포함되면 android/build.gradle.kts가 정한다.
    kotlin("jvm")
    kotlin("plugin.serialization")
}

group = "com.meowl.was2up"

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")

    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
    testLogging { events("passed", "failed", "skipped") }
}
