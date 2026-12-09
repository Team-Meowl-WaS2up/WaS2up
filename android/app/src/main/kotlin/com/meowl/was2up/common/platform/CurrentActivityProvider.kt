package com.meowl.was2up.common.platform

import android.app.Activity
import android.app.Application
import android.os.Bundle
import java.lang.ref.WeakReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 지금 화면에 떠 있는 Activity. 카카오 로그인은 로그인 창을 띄울 Activity가 필요한데,
 * 화면 계층(ViewModel·Repository 인터페이스)은 Context를 모르므로 데이터 계층이 여기서 꺼내 쓴다.
 * 약한 참조라 화면이 사라진 Activity를 붙잡지 않는다.
 */
@Singleton
class CurrentActivityProvider @Inject constructor() : Application.ActivityLifecycleCallbacks {
    private var ref: WeakReference<Activity>? = null

    fun current(): Activity? = ref?.get()?.takeUnless { it.isFinishing || it.isDestroyed }

    override fun onActivityResumed(activity: Activity) {
        ref = WeakReference(activity)
    }

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivityDestroyed(activity: Activity) {
        if (ref?.get() === activity) ref = null
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

    override fun onActivityStarted(activity: Activity) = Unit

    override fun onActivityStopped(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
}
