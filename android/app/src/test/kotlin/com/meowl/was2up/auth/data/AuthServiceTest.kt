package com.meowl.was2up.auth.data

import android.content.Context
import com.meowl.was2up.common.network.AppError
import com.meowl.was2up.common.session.FakeTokenStore
import com.meowl.was2up.common.session.SessionManager
import com.meowl.was2up.common.session.SessionState
import com.meowl.was2up.user.data.UpdateProfileRequest
import com.meowl.was2up.user.data.UserApi
import com.meowl.was2up.user.data.UserDto
import com.meowl.was2up.user.data.UserSearchDto
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class AuthServiceTest {
    // 가짜 로그인 클라이언트는 Context를 쓰지 않으므로 생성자를 거치지 않고 빈 인스턴스를 만든다.
    private val context: Context = run {
        val field = sun.misc.Unsafe::class.java.getDeclaredField("theUnsafe").apply { isAccessible = true }
        (field.get(null) as sun.misc.Unsafe).allocateInstance(android.content.ContextWrapper::class.java) as Context
    }

    private class FakeKakao(
        private val token: String? = "kakao-token",
        private val error: Throwable? = null,
        private val logoutError: Throwable? = null,
        private val unlinkError: Throwable? = null,
    ) : KakaoLoginClient {
        var logoutCalls = 0
        var unlinkCalls = 0

        override suspend fun unlink() {
            unlinkCalls++
            unlinkError?.let { throw it }
        }

        override suspend fun login(activityContext: Context): String = error?.let { throw it } ?: token!!

        override suspend fun logout() {
            logoutCalls++
            logoutError?.let { throw it }
        }
    }

    private class FakeAuthApi(private val response: LoginResponse? = null, private val error: Throwable? = null) : AuthApi {
        var received: String? = null

        override suspend fun loginWithKakao(request: KakaoLoginRequest): LoginResponse {
            received = request.kakaoAccessToken
            return error?.let { throw it } ?: response!!
        }
    }

    private class FakeUserApi(private val deleteError: Throwable? = null) : UserApi {
        var deleteCalls = 0

        override suspend fun me(): UserDto = throw UnsupportedOperationException()

        override suspend fun updateMe(request: UpdateProfileRequest): UserDto = throw UnsupportedOperationException()

        override suspend fun deleteMe() {
            deleteCalls++
            deleteError?.let { throw it }
        }

        override suspend fun search(nickname: String): List<UserSearchDto> = throw UnsupportedOperationException()
    }

    private fun repo(kakao: FakeKakao, api: AuthApi, store: FakeTokenStore = FakeTokenStore()) =
        AuthService(kakao, api, FakeUserApi(), SessionManager(store)) to store

    @Test
    fun `처음 로그인하면 카카오 토큰을 서버에 보내고 JWT를 저장하며 프로필 입력이 필요하다`() {
        val api = FakeAuthApi(LoginResponse("server-jwt", isNewUser = true))
        val (repo, store) = repo(FakeKakao(), api)

        val result = runBlocking { repo.loginWithKakao(context) }

        assertEquals(true, result.getOrThrow())
        assertEquals("kakao-token", api.received)
        assertEquals("server-jwt", store.accessToken)
        assertFalse(store.profileComplete)
    }

    @Test
    fun `기존 사용자는 프로필 입력 없이 바로 준비된다`() {
        val (repo, store) = repo(FakeKakao(), FakeAuthApi(LoginResponse("jwt", isNewUser = false)))
        val result = runBlocking { repo.loginWithKakao(context) }
        assertEquals(false, result.getOrThrow())
        assertTrue(store.profileComplete)
    }

    @Test
    fun `사용자가 카카오 로그인을 취소하면 서버를 부르지 않고 토큰도 저장하지 않는다`() {
        val api = FakeAuthApi(LoginResponse("jwt", false))
        val (repo, store) = repo(FakeKakao(error = AppError(AppError.Kind.CANCELLED)), api)

        val error = runBlocking { repo.loginWithKakao(context) }.exceptionOrNull() as AppError

        assertEquals(AppError.Kind.CANCELLED, error.kind)
        assertNull(api.received)
        assertNull(store.accessToken)
    }

    @Test
    fun `서버가 카카오 토큰을 거부하면 401 오류로 실패하고 저장하지 않는다`() {
        val http = HttpException(
            Response.error<Any>(401, """{"code":"UNAUTHORIZED","message":"카카오 로그인 정보가 올바르지 않습니다."}""".toResponseBody("application/json".toMediaType())),
        )
        val (repo, store) = repo(FakeKakao(), FakeAuthApi(error = http))

        val error = runBlocking { repo.loginWithKakao(context) }.exceptionOrNull() as AppError

        assertEquals(AppError.Kind.UNAUTHORIZED, error.kind)
        assertNull(store.accessToken)
    }

    @Test
    fun `서버에 닿지 못하면 NETWORK 오류다`() {
        val (repo, _) = repo(FakeKakao(), FakeAuthApi(error = java.io.IOException("offline")))
        val error = runBlocking { repo.loginWithKakao(context) }.exceptionOrNull() as AppError
        assertEquals(AppError.Kind.NETWORK, error.kind)
    }

    @Test
    fun `로그아웃하면 앱 토큰이 지워지고 로그인 화면 상태가 된다`() {
        val kakao = FakeKakao()
        val session = SessionManager(FakeTokenStore("jwt", profileComplete = true))
        val repo = AuthService(kakao, FakeAuthApi(), FakeUserApi(), session)

        runBlocking { repo.logout() }

        assertEquals(1, kakao.logoutCalls)
        assertEquals(SessionState.LOGGED_OUT, session.state.value)
    }

    @Test
    fun `카카오 로그아웃이 실패해도 앱 로그아웃은 끝낸다`() {
        val store = FakeTokenStore("jwt", profileComplete = true)
        val repo = AuthService(FakeKakao(logoutError = RuntimeException("kakao down")), FakeAuthApi(), FakeUserApi(), SessionManager(store))
        runBlocking { repo.logout() }
        assertNull(store.accessToken)
    }

    @Test
    fun `탈퇴하면 서버에서 지우고 카카오 연결을 끊은 뒤 로그아웃 상태가 된다`() {
        val kakao = FakeKakao()
        val users = FakeUserApi()
        val store = FakeTokenStore("jwt", profileComplete = true)
        val session = SessionManager(store)

        val result = runBlocking { AuthService(kakao, FakeAuthApi(), users, session).withdraw() }

        assertTrue(result.isSuccess)
        assertEquals(1, users.deleteCalls)
        assertEquals(1, kakao.unlinkCalls)
        assertNull(store.accessToken)
        assertEquals(SessionState.LOGGED_OUT, session.state.value)
    }

    @Test
    fun `서버 탈퇴가 실패하면 로그인 상태와 카카오 연결을 그대로 둔다`() {
        val kakao = FakeKakao()
        val store = FakeTokenStore("jwt", profileComplete = true)
        val service = AuthService(kakao, FakeAuthApi(), FakeUserApi(deleteError = java.io.IOException("offline")), SessionManager(store))

        val error = runBlocking { service.withdraw() }.exceptionOrNull() as AppError

        assertEquals(AppError.Kind.NETWORK, error.kind)
        assertEquals(0, kakao.unlinkCalls)
        assertEquals("jwt", store.accessToken)
    }

    @Test
    fun `카카오 연결 끊기가 실패해도 탈퇴는 끝난다`() {
        val store = FakeTokenStore("jwt", profileComplete = true)
        val service = AuthService(FakeKakao(unlinkError = RuntimeException("kakao down")), FakeAuthApi(), FakeUserApi(), SessionManager(store))

        val result = runBlocking { service.withdraw() }

        assertTrue(result.isSuccess)
        assertNull(store.accessToken)
    }
}
