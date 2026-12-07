package com.meowl.was2up.auth.config

import com.meowl.was2up.common.error.ErrorCode
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.MediaType
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.access.AccessDeniedHandler
import org.springframework.stereotype.Component

/**
 * 보안 필터는 컨트롤러보다 앞에서 동작해 `GlobalExceptionHandler`가 닿지 않는다.
 * 토큰이 없거나 틀린 요청(401)과 권한이 없는 요청(403)도 같은 `{code, message}` 형식으로 응답한다(SRS 7.4).
 */
@Component
class RestAuthErrorHandlers :
    AuthenticationEntryPoint,
    AccessDeniedHandler {
    override fun commence(
        request: HttpServletRequest,
        response: HttpServletResponse,
        authException: AuthenticationException,
    ) = write(response, ErrorCode.UNAUTHORIZED)

    override fun handle(
        request: HttpServletRequest,
        response: HttpServletResponse,
        accessDeniedException: AccessDeniedException,
    ) = write(response, ErrorCode.FORBIDDEN)

    private fun write(
        response: HttpServletResponse,
        errorCode: ErrorCode,
    ) {
        response.status = errorCode.status.value()
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.characterEncoding = Charsets.UTF_8.name()
        // 코드 이름과 고정 문구만 쓰므로 따옴표 이스케이프가 필요 없다.
        response.writer.write("""{"code":"${errorCode.name}","message":"${errorCode.defaultMessage}"}""")
    }
}
