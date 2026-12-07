package com.meowl.was2up.common.network

import com.meowl.was2up.recommendation.PlaceSearchException
import com.meowl.was2up.recommendation.kakao.KakaoApiException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/** 서버 오류 본문 `{ "code": "...", "message": "..." }`(SRS 7.4). */
@Serializable
internal data class ErrorBody(val code: String? = null, val message: String? = null)

/**
 * 네트워크 호출을 [Result]로 감싼다. 예외는 모두 [AppError]로 바뀌어 돌아오므로 호출하는 쪽에서 앱이 종료될 일이 없다(NFR-06).
 * 코루틴 취소는 삼키지 않고 그대로 던진다.
 */
suspend fun <T> apiCall(block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e.toAppError())
    }

/** 어떤 예외든 화면에 보여 줄 수 있는 [AppError]로 바꾼다. */
fun Throwable.toAppError(): AppError = when (this) {
    is AppError -> this
    is HttpException -> toAppError()
    is KakaoApiException -> AppError(
        kind = when (kind) {
            KakaoApiException.Kind.NETWORK -> AppError.Kind.NETWORK
            KakaoApiException.Kind.QUOTA_EXCEEDED -> AppError.Kind.QUOTA_EXCEEDED
            KakaoApiException.Kind.SERVER -> AppError.Kind.SERVER
            else -> AppError.Kind.UNKNOWN
        },
        message = message,
        cause = this,
    )
    is PlaceSearchException -> AppError(AppError.Kind.UNKNOWN, message = message, cause = this)
    is IOException -> AppError(AppError.Kind.NETWORK, message = message, cause = this)
    is SerializationException -> AppError(AppError.Kind.UNKNOWN, message = "응답을 읽을 수 없습니다", cause = this)
    else -> AppError(AppError.Kind.UNKNOWN, message = message, cause = this)
}

private fun HttpException.toAppError(): AppError {
    val body = runCatching {
        response()?.errorBody()?.string()?.let { ApiJson.decodeFromString<ErrorBody>(it) }
    }.getOrNull()
    val kind = when (code()) {
        400 -> AppError.Kind.BAD_REQUEST
        401 -> AppError.Kind.UNAUTHORIZED
        403 -> AppError.Kind.FORBIDDEN
        404 -> AppError.Kind.NOT_FOUND
        409 -> AppError.Kind.CONFLICT
        in 500..599 -> AppError.Kind.SERVER
        else -> AppError.Kind.UNKNOWN
    }
    return AppError(kind, code = body?.code, message = body?.message ?: message(), cause = this)
}
