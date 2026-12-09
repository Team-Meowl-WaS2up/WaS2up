package com.meowl.was2up.auth.data

import com.meowl.was2up.auth.domain.HomeAddress
import com.meowl.was2up.auth.domain.NicknameTakenException
import com.meowl.was2up.common.network.AppError
import com.meowl.was2up.common.session.FakeTokenStore
import com.meowl.was2up.common.session.SessionManager
import com.meowl.was2up.common.session.SessionState
import com.meowl.was2up.user.data.UpdateProfileRequest
import com.meowl.was2up.user.data.UserApi
import com.meowl.was2up.user.data.UserDto
import com.meowl.was2up.user.data.UserRepository
import com.meowl.was2up.user.data.UserSearchDto
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class RemoteProfileRepositoryTest {
    private class Api(val error: Throwable? = null) : UserApi {
        var sent: UpdateProfileRequest? = null

        override suspend fun me(): UserDto = TODO()

        override suspend fun updateMe(request: UpdateProfileRequest): UserDto {
            sent = request
            error?.let { throw it }
            return UserDto(1, request.nickname)
        }

        override suspend fun deleteMe() = TODO()

        override suspend fun search(nickname: String): List<UserSearchDto> = TODO()
    }

    private val home = HomeAddress("서울 동작구 흑석로 84", 37.5048, 126.9570)

    private fun http(status: Int, code: String) = HttpException(
        Response.error<Any>(status, """{"code":"$code","message":"x"}""".toResponseBody("application/json".toMediaType())),
    )

    @Test
    fun `저장하면 서버에 보내고 세션이 READY가 된다`() {
        val api = Api()
        val session = SessionManager(FakeTokenStore("jwt", profileComplete = false))
        runBlocking { RemoteProfileRepository(UserRepository(api, session)).updateProfile("은송", home) }

        assertEquals(UpdateProfileRequest("은송", "서울 동작구 흑석로 84", 37.5048, 126.9570), api.sent)
        assertEquals(SessionState.READY, session.state.value)
    }

    @Test
    fun `닉네임 중복(409)은 NicknameTakenException이고 세션은 그대로다`() {
        val session = SessionManager(FakeTokenStore("jwt", profileComplete = false))
        try {
            runBlocking { RemoteProfileRepository(UserRepository(Api(http(409, "NICKNAME_ALREADY_EXISTS")), session)).updateProfile("중복", home) }
            fail("예외가 던져져야 한다")
        } catch (e: NicknameTakenException) {
            assertEquals(SessionState.NEEDS_PROFILE, session.state.value)
        }
    }

    @Test
    fun `다른 오류는 AppError로 그대로 던진다`() {
        val session = SessionManager(FakeTokenStore("jwt", profileComplete = false))
        try {
            runBlocking { RemoteProfileRepository(UserRepository(Api(java.io.IOException()), session)).updateProfile("은송", home) }
            fail("예외가 던져져야 한다")
        } catch (e: AppError) {
            assertEquals(AppError.Kind.NETWORK, e.kind)
        }
    }
}
