import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// 키는 저장소에 올리지 않는다(NFR-04). android/local.properties(.gitignore)에서 읽고, 없으면 빈 값으로 빌드된다.
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun localProp(name: String, default: String = ""): String = localProps.getProperty(name)?.trim().takeUnless { it.isNullOrEmpty() } ?: default

android {
    namespace = "com.meowl.was2up"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.meowl.was2up"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"

        val nativeKey = localProp("KAKAO_NATIVE_APP_KEY")
        val restKey = localProp("KAKAO_REST_API_KEY")
        // 에뮬레이터는 10.0.2.2가 PC의 localhost다. 실제 폰은 local.properties의 SERVER_BASE_URL에 PC IP를 쓴다.
        val serverUrl = localProp("SERVER_BASE_URL", "http://10.0.2.2:8080")
        buildConfigField("String", "KAKAO_NATIVE_APP_KEY", "\"$nativeKey\"")
        buildConfigField("String", "KAKAO_REST_API_KEY", "\"$restKey\"")
        buildConfigField("String", "SERVER_BASE_URL", "\"$serverUrl\"")
        manifestPlaceholders["kakaoNativeAppKey"] = nativeKey
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(project(":recommendation"))

    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.kakao.user)
    implementation(libs.kakao.map)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
}
