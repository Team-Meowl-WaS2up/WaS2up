package com.meowl.was2up.common.error

/** 서비스가 규칙 위반을 알릴 때 던지는 예외. [GlobalExceptionHandler]가 [ErrorResponse]로 바꾼다. */
class ApiException(
    val errorCode: ErrorCode,
    message: String = errorCode.defaultMessage,
) : RuntimeException(message)
