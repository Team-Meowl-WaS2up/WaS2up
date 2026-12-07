package com.meowl.was2up.recommendation.repository

import com.meowl.was2up.recommendation.entity.Recommendation
import org.springframework.data.jpa.repository.JpaRepository

interface RecommendationRepository : JpaRepository<Recommendation, Long> {
    fun findByAppointmentIdOrderByRank(appointmentId: Long): List<Recommendation>

    fun deleteByAppointmentId(appointmentId: Long)
}
