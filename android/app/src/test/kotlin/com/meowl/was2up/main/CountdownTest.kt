package com.meowl.was2up.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class CountdownTest {
    private val seoul = ZoneId.of("Asia/Seoul")

    // 서울 기준 2026-12-10 12:00
    private val now = Instant.parse("2026-12-10T03:00:00Z")

    @Test
    fun 날짜가_달라진_만큼_D_숫자가_된다() {
        // 12-19 17:30 서울
        assertEquals(9L, daysUntil(Instant.parse("2026-12-19T08:30:00Z"), now, seoul))
    }

    @Test
    fun 오늘_밤_약속은_0일이다() {
        assertEquals(0L, daysUntil(Instant.parse("2026-12-10T14:00:00Z"), now, seoul))
    }

    @Test
    fun 내일_아침_약속은_24시간이_안_남아도_1일이다() {
        // 12-11 08:00 서울 = 20시간 뒤
        assertEquals(1L, daysUntil(Instant.parse("2026-12-10T23:00:00Z"), now, seoul))
    }

    @Test
    fun 시각이_지났으면_시작한_것이다() {
        assertTrue(hasStarted(now, now))
        assertTrue(hasStarted(now.minusSeconds(5), now))
        assertFalse(hasStarted(now.plusSeconds(1), now))
    }
}
