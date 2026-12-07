rootProject.name = "was2up-server"

plugins {
    // JDK 17이 없는 PC에서도 Gradle이 toolchain을 자동으로 받아 빌드한다.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
