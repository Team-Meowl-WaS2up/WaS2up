package com.meowl.was2up.appointment.domain

import com.meowl.was2up.appointment.NOW
import com.meowl.was2up.appointment.appointment
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration

class AppointmentPhaseTest {

    @Test
    fun 취소된_약속은_시각과_관계없이_취소됨이다() {
        val canceled = appointment(id = 1, status = AppointmentStatus.CANCELED, recommendedStation = "합정역")
        assertEquals(AppointmentPhase.CANCELED, canceled.phaseAt(NOW))
    }

    @Test
    fun 시작_시각이_지났으면_지난_약속이다() {
        val past = appointment(id = 1, startsIn = Duration.ofHours(-1), recommendedStation = "합정역")
        assertEquals(AppointmentPhase.PAST, past.phaseAt(NOW))
    }

    @Test
    fun 시작_시각이_지금이면_지난_약속이다() {
        assertEquals(AppointmentPhase.PAST, appointment(id = 1, startsIn = Duration.ZERO).phaseAt(NOW))
    }

    @Test
    fun 추천_결과가_있으면_추천_완료다() {
        val recommended = appointment(id = 1, recommendedStation = "합정역")
        assertEquals(AppointmentPhase.RECOMMENDED, recommended.phaseAt(NOW))
    }

    @Test
    fun 참여자가_한_명이면_친구_초대가_필요하다() {
        assertEquals(AppointmentPhase.NEEDS_PARTICIPANTS, appointment(id = 1, participantCount = 1).phaseAt(NOW))
    }

    @Test
    fun 참여자가_두_명_이상이면_추천_가능이다() {
        assertEquals(AppointmentPhase.READY, appointment(id = 1, participantCount = 2).phaseAt(NOW))
    }
}
