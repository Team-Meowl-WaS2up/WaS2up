package com.meowl.was2up.auth.dto

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.validation.constraints.NotBlank

data class KakaoLoginRequest(
    /** 카카오 로그인 SDK가 앱에 준 액세스 토큰. 응답의 `accessToken`(서버 JWT)과 다른 값이다. */
    @field:NotBlank
    val kakaoAccessToken: String,
)

data class LoginResponse(
    /** 서버가 발급한 JWT. 이후 요청의 `Authorization: Bearer` 헤더에 넣는다. */
    val accessToken: String,
    /** 프로필(닉네임)이 아직 없으면 true. 앱은 true면 프로필 입력 화면으로 보낸다. */
    @get:JsonProperty("isNewUser")
    val isNewUser: Boolean,
)
