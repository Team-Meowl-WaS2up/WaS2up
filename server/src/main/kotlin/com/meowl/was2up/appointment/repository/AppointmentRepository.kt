package com.meowl.was2up.appointment.repository

import com.meowl.was2up.appointment.entity.Appointment
import com.meowl.was2up.appointment.entity.AppointmentStatus
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant

interface AppointmentRepository : JpaRepository<Appointment, Long> {
    fun findByInviteCode(inviteCode: String): Appointment?

    /** 내가 참여한, 취소되지 않았고 아직 시작 전인 약속. 가까운 순. */
    @Query(
        """
        select a from Appointment a join fetch a.host
        where a.id in (select p.appointment.id from Participant p where p.user.id = :userId)
          and a.status = :active and a.startsAt > :now
        order by a.startsAt asc, a.id asc
        """,
    )
    fun findUpcoming(
        @Param("userId") userId: Long,
        @Param("active") active: AppointmentStatus,
        @Param("now") now: Instant,
    ): List<Appointment>

    /** 내가 참여한, 취소됐거나 시작 시각이 지난 약속. 최근 순. */
    @Query(
        """
        select a from Appointment a join fetch a.host
        where a.id in (select p.appointment.id from Participant p where p.user.id = :userId)
          and (a.status = :canceled or a.startsAt <= :now)
        order by a.startsAt desc, a.id desc
        """,
    )
    fun findPast(
        @Param("userId") userId: Long,
        @Param("canceled") canceled: AppointmentStatus,
        @Param("now") now: Instant,
    ): List<Appointment>

    /** 참여자·키워드·추천은 DB의 연쇄 삭제(ON DELETE CASCADE)로 함께 지워진다. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Appointment a where a.id = :id")
    fun deleteCascadingById(
        @Param("id") id: Long,
    )

    @Query("select a from Appointment a join fetch a.host where a.id = :id")
    fun findWithHostById(
        @Param("id") id: Long,
    ): Appointment?
}
