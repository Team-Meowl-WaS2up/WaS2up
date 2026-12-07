package com.meowl.was2up.auth.config

import org.springframework.boot.context.properties.ConfigurationProperties

/** `app.jwt.*` 설정. 비밀 키는 환경 변수 `JWT_SECRET`으로만 받는다(NFR-04). */
@ConfigurationProperties(prefix = "app.jwt")
data class JwtProperties(
    val secret: String,
    val expirationDays: Long = 21,
) {
    init {
        // HS256은 키가 32바이트보다 짧으면 안전하지 않다. 약한 키로 몰래 돌아가지 않도록 시작 단계에서 막는다.
        require(secret.toByteArray(Charsets.UTF_8).size >= MIN_SECRET_BYTES) {
            "JWT_SECRET은 ${MIN_SECRET_BYTES}바이트(영문 기준 ${MIN_SECRET_BYTES}자) 이상이어야 합니다."
        }
        require(expirationDays > 0) { "app.jwt.expiration-days는 1 이상이어야 합니다." }
    }

    companion object {
        const val MIN_SECRET_BYTES = 32
    }
}
