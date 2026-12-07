pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // 카카오 SDK(로그인, 지도)는 Maven Central에 없다.
        maven("https://devrepo.kakao.com/nexus/content/groups/public/")
    }
}

rootProject.name = "WaS2up"
include(":app")
// 순수 Kotlin 추천 모듈(NFR-07). 안쪽의 settings.gradle.kts는 이렇게 포함되면 무시된다.
include(":recommendation")
