package com.meowl.was2up.appointment.entity

import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.test.assertEquals

/** 약속 상태 계산(FR-A-10). 스프링 없이 경계값을 확인한다. */
class AppointmentPhaseTest {
    private val now = Instant.parse("2026-12-10T12:00:00Z")

    @Test
    fun `취소되지 않았고 시작 전이면 UPCOMING이다`() {
        assertEquals(AppointmentPhase.UPCOMING, AppointmentPhase.of(AppointmentStatus.ACTIVE, now.plusSeconds(1), now))
    }

    @Test
    fun `시작 시각이 정확히 지금이면 PAST이다`() {
        assertEquals(AppointmentPhase.PAST, AppointmentPhase.of(AppointmentStatus.ACTIVE, now, now))
    }

    @Test
    fun `시작 시각이 지났으면 PAST이다`() {
        assertEquals(AppointmentPhase.PAST, AppointmentPhase.of(AppointmentStatus.ACTIVE, now.minusSeconds(1), now))
    }

    @Test
    fun `취소된 약속은 시각과 상관없이 CANCELED이다`() {
        assertEquals(AppointmentPhase.CANCELED, AppointmentPhase.of(AppointmentStatus.CANCELED, now.plusSeconds(3600), now))
        assertEquals(AppointmentPhase.CANCELED, AppointmentPhase.of(AppointmentStatus.CANCELED, now.minusSeconds(3600), now))
    }
}
