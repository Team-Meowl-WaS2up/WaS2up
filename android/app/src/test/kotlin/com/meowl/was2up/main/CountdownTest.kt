package com.meowl.was2up.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class CountdownTest {
    private val now = Instant.parse("2026-12-10T00:00:00Z")

    @Test
    fun 남은_시간을_일_시_분_초로_나눈다() {
        val c = countdownOf(now.plusSeconds(3 * 86_400L + 4 * 3_600 + 12 * 60 + 9), now)

        assertEquals(Countdown(3, 4, 12, 9, started = false), c)
    }

    @Test
    fun 하루_안으로_남으면_일은_0이다() {
        val c = countdownOf(now.plusSeconds(5 * 3_600L + 1), now)

        assertEquals(0L, c.days)
        assertEquals(5, c.hours)
        assertEquals(1, c.seconds)
    }

    @Test
    fun 초_아래는_버린다() {
        val c = countdownOf(now.plusMillis(1_999), now)

        assertEquals(1, c.seconds)
    }

    @Test
    fun 시각이_지났으면_시작한_것이다() {
        assertTrue(countdownOf(now, now).started)
        assertTrue(countdownOf(now.minusSeconds(5), now).started)
        assertFalse(countdownOf(now.plusSeconds(1), now).started)
    }
}
