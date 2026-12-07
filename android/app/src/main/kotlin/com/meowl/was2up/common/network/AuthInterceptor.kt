package com.meowl.was2up.common.network

import com.meowl.was2up.auth.data.TokenStore
import okhttp3.Interceptor
import okhttp3.Response

/**
 * 모든 요청에 서버 JWT를 붙이는 유일한 곳이다(컨벤션 5절). 로그인 API는 토큰 없이 부른다.
 * 토큰을 들고 보낸 요청이 401을 받으면 만료·위조로 보고 [onUnauthorized]를 불러 로그인 화면으로 돌려보낸다.
 */
class AuthInterceptor(
    private val tokens: TokenStore,
    private val onUnauthorized: () -> Unit,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val token = tokens.accessToken
        val isLogin = request.url.encodedPath.endsWith(LOGIN_PATH)
        val authed = if (token != null && !isLogin) {
            request.newBuilder().header("Authorization", "Bearer $token").build()
        } else {
            request
        }
        val response = chain.proceed(authed)
        if (response.code == 401 && token != null && !isLogin) onUnauthorized()
        return response
    }

    private companion object {
        const val LOGIN_PATH = "/auth/kakao"
    }
}
