package com.meowl.was2up.auth.data

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 서버 JWT와 "프로필 입력을 마쳤는지"를 저장한다. 로그아웃하면 지운다(FR-U-04).
 * 토큰은 앱 전용 저장소(`MODE_PRIVATE`)에 두고, 백업·기기 이전에서도 제외돼 있다(NFR-04).
 */
interface TokenStore {
    /** 로그인하지 않았으면 null. 네트워크 스레드에서도 읽으므로 빨라야 한다. */
    val accessToken: String?

    /** 카카오 가입 직후 닉네임·집 주소를 아직 입력하지 않았으면 false. */
    val profileComplete: Boolean

    fun save(accessToken: String, profileComplete: Boolean)

    fun markProfileComplete()

    fun clear()
}

@Singleton
class SharedPrefsTokenStore @Inject constructor(
    @ApplicationContext context: Context,
) : TokenStore {
    private val prefs = context.getSharedPreferences("auth", Context.MODE_PRIVATE)

    @Volatile
    private var cached: String? = prefs.getString(KEY_TOKEN, null)

    override val accessToken: String? get() = cached

    override val profileComplete: Boolean get() = prefs.getBoolean(KEY_PROFILE_COMPLETE, false)

    override fun save(accessToken: String, profileComplete: Boolean) {
        cached = accessToken
        prefs.edit {
            putString(KEY_TOKEN, accessToken)
            putBoolean(KEY_PROFILE_COMPLETE, profileComplete)
        }
    }

    override fun markProfileComplete() = prefs.edit { putBoolean(KEY_PROFILE_COMPLETE, true) }

    override fun clear() {
        cached = null
        prefs.edit { clear() }
    }

    private companion object {
        const val KEY_TOKEN = "access_token"
        const val KEY_PROFILE_COMPLETE = "profile_complete"
    }
}
