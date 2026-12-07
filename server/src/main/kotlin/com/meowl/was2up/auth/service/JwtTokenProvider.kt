package com.meowl.was2up.auth.service

import com.meowl.was2up.auth.config.JwtProperties
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.stereotype.Component
import java.time.Instant
import java.time.temporal.ChronoUnit

/** 서버 자체 JWT를 발급한다. 토큰의 `sub`는 사용자 id다. 검증은 Spring Security가 한다. */
@Component
class JwtTokenProvider(
    private val encoder: JwtEncoder,
    private val properties: JwtProperties,
) {
    fun issue(
        userId: Long,
        now: Instant = Instant.now(),
    ): String {
        val claims =
            JwtClaimsSet
                .builder()
                .subject(userId.toString())
                .issuedAt(now)
                .expiresAt(now.plus(properties.expirationDays, ChronoUnit.DAYS))
                .build()
        val header = JwsHeader.with(MacAlgorithm.HS256).build()
        return encoder.encode(JwtEncoderParameters.from(header, claims)).tokenValue
    }
}
