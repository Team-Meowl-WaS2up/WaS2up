package com.meowl.was2up.appointment.repository

import com.meowl.was2up.appointment.entity.Participant
import org.springframework.data.jpa.repository.JpaRepository

interface ParticipantRepository : JpaRepository<Participant, Long> {
    fun findByAppointmentId(appointmentId: Long): List<Participant>

    fun findByAppointmentIdAndUserId(
        appointmentId: Long,
        userId: Long,
    ): Participant?

    fun existsByAppointmentIdAndUserId(
        appointmentId: Long,
        userId: Long,
    ): Boolean
}
