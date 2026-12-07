package com.meowl.was2up.appointment.repository

import com.meowl.was2up.appointment.entity.Participant
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

/** 약속별 참여자 수 한 줄. */
interface ParticipantCountRow {
    val appointmentId: Long
    val participantCount: Long
}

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

    /** 상세 화면용. 참여자와 사용자 정보를 한 번에 가져온다. */
    @Query("select p from Participant p join fetch p.user where p.appointment.id = :appointmentId order by p.id")
    fun findWithUserByAppointmentId(
        @Param("appointmentId") appointmentId: Long,
    ): List<Participant>

    /** 목록 카드용. 약속마다 따로 세지 않고 한 번에 센다. */
    @Query(
        """
        select p.appointment.id as appointmentId, count(p) as participantCount
        from Participant p where p.appointment.id in :appointmentIds group by p.appointment.id
        """,
    )
    fun countByAppointmentIds(
        @Param("appointmentIds") appointmentIds: Collection<Long>,
    ): List<ParticipantCountRow>
}
