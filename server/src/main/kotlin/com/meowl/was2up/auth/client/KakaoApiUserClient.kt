package com.meowl.was2up.auth.client

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import com.meowl.was2up.common.error.ApiException
import com.meowl.was2up.common.error.ErrorCode
import org.springframework.http.HttpHeaders
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import java.time.Duration

/** 카카오 사용자 정보 API(`/v2/user/me`)로 토큰을 검증한다(SRS 7.2). */
@Component
class KakaoApiUserClient : KakaoUserClient {
    // Spring Boot 4는 RestClient.Builder 빈을 기본으로 만들지 않으므로 직접 만든다. 카카오가 응답하지 않아도 오래 붙잡히지 않게 시간 제한을 둔다.
    private val client =
        RestClient
            .builder()
            .baseUrl("https://kapi.kakao.com")
            .requestFactory(
                SimpleClientHttpRequestFactory().apply {
                    setConnectTimeout(Duration.ofSeconds(3))
                    setReadTimeout(Duration.ofSeconds(5))
                },
            ).build()

    override fun fetchProfile(accessToken: String): KakaoProfile {
        val response =
            try {
                client
                    .get()
                    .uri("/v2/user/me")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
                    .retrieve()
                    .body(KakaoMeResponse::class.java)
            } catch (e: HttpClientErrorException) {
                // 만료·위조·다른 앱의 토큰이면 카카오가 4xx를 준다. 카카오 서버 장애(5xx)는 그대로 올려 500이 된다.
                throw ApiException(ErrorCode.UNAUTHORIZED, "카카오 로그인 정보가 올바르지 않습니다.")
            }
        response ?: throw ApiException(ErrorCode.UNAUTHORIZED, "카카오 로그인 정보가 올바르지 않습니다.")
        val account = response.kakaoAccount
        // 이메일 동의를 안 했거나 인증되지 않은 이메일이면 쓰지 않는다.
        val email = account?.email?.takeIf { account.isEmailValid != false && account.isEmailVerified != false }
        return KakaoProfile(id = response.id, email = email)
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class KakaoMeResponse(
        val id: Long,
        @JsonProperty("kakao_account") val kakaoAccount: KakaoAccount? = null,
    )

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class KakaoAccount(
        val email: String? = null,
        @JsonProperty("is_email_valid") val isEmailValid: Boolean? = null,
        @JsonProperty("is_email_verified") val isEmailVerified: Boolean? = null,
    )
}
