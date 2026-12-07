package com.meowl.was2up.common.session

import com.meowl.was2up.auth.data.TokenStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class SessionState {
    /** 로그인하지 않았다. 로그인 화면(SCR-01)을 보여 준다. */
    LOGGED_OUT,

    /** 로그인했지만 닉네임·집 주소를 아직 입력하지 않았다. SCR-01의 프로필 입력 단계다(FR-U-02). */
    NEEDS_PROFILE,

    /** 홈(SCR-02)으로 갈 수 있다. */
    READY,
}

/**
 * 로그인 상태의 단일 출처. 시작 화면과 "토큰이 만료돼 로그인 화면으로 돌아가기"를 모두 이 상태로 정한다(FR-U-01).
 */
@Singleton
class SessionManager @Inject constructor(
    private val tokens: TokenStore,
) {
    private val _state = MutableStateFlow(current())
    val state: StateFlow<SessionState> = _state.asStateFlow()

    fun onLoggedIn(accessToken: String, isNewUser: Boolean) {
        tokens.save(accessToken, profileComplete = !isNewUser)
        _state.value = current()
    }

    /** 프로필(닉네임·집 주소)을 서버에 저장했다. */
    fun onProfileCompleted() {
        tokens.markProfileComplete()
        _state.value = current()
    }

    fun onLoggedOut() {
        tokens.clear()
        _state.value = SessionState.LOGGED_OUT
    }

    /** 서버가 토큰을 거부했다(만료·위조·탈퇴). */
    fun onUnauthorized() = onLoggedOut()

    private fun current(): SessionState = when {
        tokens.accessToken == null -> SessionState.LOGGED_OUT
        !tokens.profileComplete -> SessionState.NEEDS_PROFILE
        else -> SessionState.READY
    }
}
