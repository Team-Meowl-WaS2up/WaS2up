package com.meowl.was2up.common.error

/** 모든 오류 응답 본문: `{ "code": "APPOINTMENT_NOT_FOUND", "message": "..." }` (SRS 7.4) */
data class ErrorResponse(
    val code: String,
    val message: String,
) {
    companion object {
        fun of(
            errorCode: ErrorCode,
            message: String = errorCode.defaultMessage,
        ) = ErrorResponse(errorCode.name, message)
    }
}
