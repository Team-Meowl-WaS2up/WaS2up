package com.meowl.was2up

import android.app.Application
import com.kakao.sdk.common.KakaoSdk
import com.meowl.was2up.common.platform.CurrentActivityProvider
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class Was2upApplication : Application() {
    @Inject lateinit var activities: CurrentActivityProvider

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(activities)
        // 키가 없는 빌드(local.properties 미설정)도 앱은 떠야 한다. 이 경우 카카오 로그인만 실패한다.
        if (BuildConfig.KAKAO_NATIVE_APP_KEY.isNotBlank()) {
            KakaoSdk.init(this, BuildConfig.KAKAO_NATIVE_APP_KEY)
        }
    }
}
