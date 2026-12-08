package com.meowl.was2up.auth.data

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.POST

/** SRS 7.2: 카카오 액세스 토큰을 서버에 보내 서버 JWT를 받는다. */
interface AuthApi {
    @POST("api/v1/auth/kakao")
    suspend fun loginWithKakao(@Body request: KakaoLoginRequest): LoginResponse
}

@Serializable
data class KakaoLoginRequest(val kakaoAccessToken: String)

@Serializable
data class LoginResponse(
    /** 서버가 발급한 JWT. 이후 모든 요청의 `Authorization: Bearer`에 들어간다. */
    val accessToken: String,
    /** 닉네임·집 주소를 아직 입력하지 않았으면 true. 앱은 프로필 입력 화면으로 보낸다. */
    val isNewUser: Boolean,
)
