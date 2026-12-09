package com.meowl.was2up.common.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Base64

class JwtSubjectTest {
    private fun token(payload: String) =
        "e30." + Base64.getUrlEncoder().withoutPadding().encodeToString(payload.toByteArray()) + ".sig"

    @Test
    fun `sub가 문자열이어도 숫자여도 사용자 id를 읽는다`() {
        assertEquals(42L, jwtSubject(token("""{"sub":"42","exp":1}""")))
        assertEquals(7L, jwtSubject(token("""{"exp":1,"sub":7}""")))
    }

    @Test
    fun `읽을 수 없는 토큰은 null이다`() {
        assertNull(jwtSubject("not-a-jwt"))
        assertNull(jwtSubject(token("""{"exp":1}""")))
        assertNull(jwtSubject(token("""{"sub":"abc"}""")))
    }
}
