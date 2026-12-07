package com.meowl.was2up.auth.domain

/** 카카오 로그인 결과(서버 LoginResponse). [isNewUser]면 프로필 입력으로 보낸다. */
data class LoginResult(val isNewUser: Boolean)

/** 사용자가 카카오 로그인 창을 닫았다. 오류 문구 없이 로그인 화면에 머문다. */
class LoginCanceledException : Exception("Kakao login canceled")

interface AuthRepository {
    /**
     * 카카오 로그인 후 서버(`POST /auth/kakao`)에서 토큰을 받아 저장한다(FR-U-01).
     * @throws LoginCanceledException 사용자가 로그인을 취소하면
     */
    suspend fun loginWithKakao(): LoginResult
}
