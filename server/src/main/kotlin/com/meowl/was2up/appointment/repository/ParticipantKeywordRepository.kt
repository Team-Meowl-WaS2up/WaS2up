package com.meowl.was2up.appointment.repository

import com.meowl.was2up.appointment.entity.ParticipantKeyword
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

/** 약속에 속한 키워드 한 줄(목록 카드의 합집합 계산용). */
interface AppointmentKeywordRow {
    val appointmentId: Long
    val keyword: String
}

/** 참여자에 속한 키워드 한 줄(상세 화면용). */
interface ParticipantKeywordRow {
    val participantId: Long
    val keyword: String
}

interface ParticipantKeywordRepository : JpaRepository<ParticipantKeyword, Long> {
    fun findByParticipantId(participantId: Long): List<ParticipantKeyword>

    /** 참여자를 지우기 전에 그 사람의 키워드를 먼저 지운다. */
    fun deleteByParticipantId(participantId: Long)

    @Query(
        """
        select p.appointment.id as appointmentId, k.keyword as keyword
        from ParticipantKeyword k join k.participant p where p.appointment.id in :appointmentIds
        """,
    )
    fun findRowsByAppointmentIds(
        @Param("appointmentIds") appointmentIds: Collection<Long>,
    ): List<AppointmentKeywordRow>

    @Query(
        """
        select k.participant.id as participantId, k.keyword as keyword
        from ParticipantKeyword k where k.participant.id in :participantIds order by k.id
        """,
    )
    fun findRowsByParticipantIds(
        @Param("participantIds") participantIds: Collection<Long>,
    ): List<ParticipantKeywordRow>
}
