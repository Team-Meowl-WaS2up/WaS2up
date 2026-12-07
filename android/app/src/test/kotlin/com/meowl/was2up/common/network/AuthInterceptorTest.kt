package com.meowl.was2up.common.network

import com.meowl.was2up.common.session.FakeTokenStore
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class AuthInterceptorTest {
    private lateinit var server: MockWebServer
    private var unauthorizedCalls = 0

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        unauthorizedCalls = 0
    }

    @After
    fun tearDown() = server.shutdown()

    private fun client(token: String?) = OkHttpClient.Builder()
        .addInterceptor(AuthInterceptor(FakeTokenStore(token)) { unauthorizedCalls++ })
        .build()

    private fun get(client: OkHttpClient, path: String) =
        client.newCall(Request.Builder().url(server.url(path)).build()).execute().use { it.code }

    @Test
    fun `토큰이 있으면 Authorization 헤더를 붙인다`() {
        server.enqueue(MockResponse().setResponseCode(200))
        get(client("jwt-123"), "/api/v1/users/me")
        assertEquals("Bearer jwt-123", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `토큰이 없으면 헤더를 붙이지 않는다`() {
        server.enqueue(MockResponse().setResponseCode(200))
        get(client(null), "/api/v1/users/me")
        assertNull(server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `로그인 요청에는 토큰을 붙이지 않는다`() {
        server.enqueue(MockResponse().setResponseCode(200))
        get(client("old-jwt"), "/api/v1/auth/kakao")
        assertNull(server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `토큰을 들고 401을 받으면 세션 만료를 알린다`() {
        server.enqueue(MockResponse().setResponseCode(401))
        assertEquals(401, get(client("expired"), "/api/v1/appointments"))
        assertEquals(1, unauthorizedCalls)
    }

    @Test
    fun `로그인 요청의 401은 세션 만료로 보지 않는다`() {
        server.enqueue(MockResponse().setResponseCode(401))
        get(client("jwt"), "/api/v1/auth/kakao")
        assertEquals(0, unauthorizedCalls)
    }

    @Test
    fun `토큰이 없던 요청의 401은 세션 만료로 보지 않는다`() {
        server.enqueue(MockResponse().setResponseCode(401))
        get(client(null), "/api/v1/appointments")
        assertEquals(0, unauthorizedCalls)
    }
}
