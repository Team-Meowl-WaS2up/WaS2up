package com.meowl.was2up.common.network

import com.meowl.was2up.recommendation.kakao.KakaoApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class ApiCallTest {
    private fun http(status: Int, body: String) =
        HttpException(Response.error<Any>(status, body.toResponseBody("application/json".toMediaType())))

    private fun errorOf(e: Throwable): AppError = runBlocking { apiCall<Unit> { throw e } }.exceptionOrNull() as AppError

    @Test
    fun `성공하면 값을 그대로 돌려준다`() {
        assertEquals(7, runBlocking { apiCall { 7 } }.getOrThrow())
    }

    @Test
    fun `서버 오류 본문의 code와 message를 읽는다`() {
        val e = errorOf(http(409, """{"code":"NICKNAME_ALREADY_EXISTS","message":"이미 사용 중인 닉네임입니다."}"""))
        assertEquals(AppError.Kind.CONFLICT, e.kind)
        assertEquals("NICKNAME_ALREADY_EXISTS", e.code)
        assertEquals("이미 사용 중인 닉네임입니다.", e.message)
    }

    @Test
    fun `HTTP 상태별로 종류를 나눈다`() {
        val expected = mapOf(
            400 to AppError.Kind.BAD_REQUEST,
            401 to AppError.Kind.UNAUTHORIZED,
            403 to AppError.Kind.FORBIDDEN,
            404 to AppError.Kind.NOT_FOUND,
            409 to AppError.Kind.CONFLICT,
            500 to AppError.Kind.SERVER,
            503 to AppError.Kind.SERVER,
        )
        expected.forEach { (status, kind) -> assertEquals("HTTP $status", kind, errorOf(http(status, "{}")).kind) }
    }

    @Test
    fun `본문이 JSON이 아니어도 앱이 종료되지 않고 종류만 돌려준다`() {
        val e = errorOf(http(500, "<html>Bad Gateway</html>"))
        assertEquals(AppError.Kind.SERVER, e.kind)
        assertEquals(null, e.code)
    }

    @Test
    fun `네트워크 오류는 NETWORK이고 다시 시도할 수 있다`() {
        val e = errorOf(IOException("offline"))
        assertEquals(AppError.Kind.NETWORK, e.kind)
        assertTrue(e.isRetryable)
        assertEquals(com.meowl.was2up.R.string.common_error_network, e.messageRes)
    }

    @Test
    fun `카카오 API 오류도 같은 AppError로 바뀐다`() {
        assertEquals(AppError.Kind.NETWORK, errorOf(KakaoApiException(0, "offline")).kind)
        assertEquals(AppError.Kind.QUOTA_EXCEEDED, errorOf(KakaoApiException(429, "quota")).kind)
        assertFalse(errorOf(KakaoApiException(401, "key")).isRetryable)
    }

    @Test
    fun `예상하지 못한 예외도 UNKNOWN으로 감싼다`() {
        assertEquals(AppError.Kind.UNKNOWN, errorOf(IllegalStateException("boom")).kind)
    }

    @Test
    fun `코루틴 취소는 삼키지 않고 그대로 던진다`() {
        try {
            runBlocking { apiCall<Unit> { throw CancellationException("cancel") } }
            fail("취소 예외가 던져져야 한다")
        } catch (e: CancellationException) {
            // 기대한 동작
        }
    }
}
