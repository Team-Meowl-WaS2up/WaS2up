package com.meowl.was2up.auth.client

/** 카카오 사용자 id와, 동의했고 인증된 경우의 이메일. */
data class KakaoProfile(
    val id: Long,
    val email: String? = null,
)

/** 카카오 액세스 토큰으로 카카오 사용자 정보를 확인한다. 테스트에서는 가짜로 바꿔 끼운다. */
interface KakaoUserClient {
    /** 토큰이 올바르면 카카오 사용자 정보를 돌려주고, 거부된 토큰이면 `ApiException(UNAUTHORIZED)`를 던진다. */
    fun fetchProfile(accessToken: String): KakaoProfile
}
