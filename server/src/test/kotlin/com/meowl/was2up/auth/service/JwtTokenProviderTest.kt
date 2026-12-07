package com.meowl.was2up.auth.service

import com.meowl.was2up.auth.config.JwtConfig
import com.meowl.was2up.auth.config.JwtProperties
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.security.oauth2.jwt.JwtException
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.test.assertEquals

/** 스프링 컨텍스트 없이 토큰 발급과 검증만 확인한다. */
class JwtTokenProviderTest {
    private val properties = JwtProperties(secret = "unit-test-secret-key-0123456789abcdef-0123", expirationDays = 21)
    private val config = JwtConfig()
    private val provider = JwtTokenProvider(config.jwtEncoder(properties), properties)
    private val decoder = config.jwtDecoder(properties)

    @Test
    fun `발급한 토큰에서 사용자 id를 읽고 만료는 21일 뒤이다`() {
        val now = Instant.now().truncatedTo(ChronoUnit.SECONDS)

        val jwt = decoder.decode(provider.issue(userId = 42L, now = now))

        assertEquals("42", jwt.subject)
        assertEquals(now.plus(21, ChronoUnit.DAYS), jwt.expiresAt)
    }

    @Test
    fun `만료된 토큰은 거부한다`() {
        val token = provider.issue(userId = 1L, now = Instant.now().minus(30, ChronoUnit.DAYS))

        assertThrows<JwtException> { decoder.decode(token) }
    }

    @Test
    fun `다른 키로 서명한 토큰은 거부한다`() {
        val otherProperties = JwtProperties(secret = "another-secret-key-0123456789abcdef-0123456", expirationDays = 21)
        val forged = JwtTokenProvider(config.jwtEncoder(otherProperties), otherProperties).issue(userId = 1L)

        assertThrows<JwtException> { decoder.decode(forged) }
    }

    @Test
    fun `비밀 키가 32바이트보다 짧으면 설정을 만들 수 없다`() {
        assertThrows<IllegalArgumentException> { JwtProperties(secret = "too-short") }
    }
}
