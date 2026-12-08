package com.meowl.was2up.appointment.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class CanRequestRecommendationTest {

    private fun detail(
        phase: AppointmentPhase = AppointmentPhase.UPCOMING,
        participantCount: Int = 2,
        recommended: Boolean = false,
    ) = AppointmentDetail(
        id = 1,
        title = "약속",
        startsAt = Instant.parse("2026-12-14T10:00:00Z"),
        phase = phase,
        isHost = true,
        keywords = emptyList(),
        participants = List(participantCount) {
            Participant(userId = it.toLong(), nickname = "친구$it", isHost = it == 0, start = null, keywords = emptyList())
        },
        recommendations = if (recommended) listOf(RecommendedStation(rank = 1, stationName = "합정역")) else emptyList(),
    )

    @Test
    fun 예정_약속에_참여자가_두_명이면_추천받을_수_있다() {
        assertTrue(detail().canRequestRecommendation)
    }

    @Test
    fun 참여자가_한_명이면_추천받을_수_없다() {
        assertFalse(detail(participantCount = 1).canRequestRecommendation)
    }

    @Test
    fun 이미_추천받았으면_다시_추천받기_버튼을_보이지_않는다() {
        assertFalse(detail(recommended = true).canRequestRecommendation)
    }

    @Test
    fun 지난_약속과_취소된_약속은_추천받을_수_없다() {
        assertFalse(detail(phase = AppointmentPhase.PAST).canRequestRecommendation)
        assertFalse(detail(phase = AppointmentPhase.CANCELED).canRequestRecommendation)
    }
}
