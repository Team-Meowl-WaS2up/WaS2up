package com.meowl.was2up

import com.meowl.was2up.auth.client.KakaoProfile
import com.meowl.was2up.auth.client.KakaoUserClient
import com.meowl.was2up.common.error.ApiException
import com.meowl.was2up.common.error.ErrorCode
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary

/** 실제 카카오 서버 없이 로그인 흐름을 테스트하기 위한 가짜. [register]한 토큰만 통과한다. */
class FakeKakaoUserClient : KakaoUserClient {
    private val accounts = mutableMapOf<String, KakaoProfile>()

    fun register(
        kakaoAccessToken: String,
        kakaoId: Long,
        email: String? = null,
    ) {
        accounts[kakaoAccessToken] = KakaoProfile(kakaoId, email)
    }

    override fun fetchProfile(accessToken: String): KakaoProfile =
        accounts[accessToken] ?: throw ApiException(ErrorCode.UNAUTHORIZED, "카카오 로그인 정보가 올바르지 않습니다.")
}

@TestConfiguration(proxyBeanMethods = false)
class FakeKakaoConfig {
    @Bean
    @Primary
    fun fakeKakaoUserClient(): FakeKakaoUserClient = FakeKakaoUserClient()
}
