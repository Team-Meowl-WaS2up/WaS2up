package com.meowl.was2up.appointment.repository

import com.meowl.was2up.appointment.entity.ParticipantKeyword
import org.springframework.data.jpa.repository.JpaRepository

interface ParticipantKeywordRepository : JpaRepository<ParticipantKeyword, Long> {
    fun findByParticipantId(participantId: Long): List<ParticipantKeyword>
}
