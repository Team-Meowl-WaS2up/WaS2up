package com.meowl.was2up.appointment.ui

import com.meowl.was2up.appointment.domain.AppointmentDetail
import com.meowl.was2up.appointment.domain.AppointmentEditRepository
import com.meowl.was2up.appointment.domain.AppointmentFilter
import com.meowl.was2up.appointment.domain.AppointmentNotFoundException
import com.meowl.was2up.appointment.domain.AppointmentPhase
import com.meowl.was2up.appointment.domain.AppointmentRepository
import com.meowl.was2up.appointment.domain.AppointmentSummary
import com.meowl.was2up.appointment.domain.Participant
import com.meowl.was2up.appointment.domain.ParticipantRepository
import com.meowl.was2up.appointment.domain.UserSummary
import java.time.Instant

/** 상세 조회만 하는 가짜 저장소. [detail]이 null이면 없는 약속이다. */
class FakeDetailRepository(var detail: AppointmentDetail?) : AppointmentRepository {
    var failure: Exception? = null
    var requests = 0

    override suspend fun getAppointments(filter: AppointmentFilter): List<AppointmentSummary> = error("not used")

    override suspend fun getAppointment(id: Long): AppointmentDetail {
        requests++
        failure?.let { throw it }
        return detail ?: throw AppointmentNotFoundException(id)
    }
}

/** 호출을 기록하는 가짜 편집 저장소. [failure]가 있으면 모든 호출이 실패한다. */
class FakeEditRepository : AppointmentEditRepository {
    var failure: Exception? = null
    val calls = mutableListOf<String>()
    var created: Pair<String, Instant>? = null
    var updated: Triple<Long, String, Instant>? = null

    override suspend fun createAppointment(title: String, startsAt: Instant): AppointmentDetail {
        record("create")
        created = title to startsAt
        return detail(id = 42, title = title, startsAt = startsAt)
    }

    override suspend fun updateAppointment(id: Long, title: String, startsAt: Instant): AppointmentDetail {
        record("update")
        updated = Triple(id, title, startsAt)
        return detail(id = id, title = title, startsAt = startsAt)
    }

    override suspend fun cancelAppointment(id: Long) = record("cancel $id")

    override suspend fun deleteAppointment(id: Long) = record("delete $id")

    private fun record(call: String) {
        calls += call
        failure?.let { throw it }
    }
}

/** 나가기·내보내기 호출만 기록하는 가짜 저장소. */
class FakeParticipantRepository : ParticipantRepository {
    var failure: Exception? = null
    val removed = mutableListOf<Pair<Long, Long>>()

    override suspend fun searchUsers(nickname: String): List<UserSummary> = emptyList()

    var joinResult: Result<Long> = Result.success(0L)
    val joinedCodes = mutableListOf<String>()

    override suspend fun joinByCode(code: String): Long {
        joinedCodes += code
        return joinResult.getOrThrow()
    }

    override suspend fun invite(appointmentId: Long, userId: Long): AppointmentDetail = error("not used")

    override suspend fun removeParticipant(appointmentId: Long, userId: Long) {
        removed += appointmentId to userId
        failure?.let { throw it }
    }
}

fun participant(userId: Long, isHost: Boolean = false, isMe: Boolean = false) = Participant(
    userId = userId,
    nickname = "user$userId",
    isHost = isHost,
    start = null,
    keywords = emptyList(),
    isMe = isMe,
)

fun detail(
    id: Long = 1,
    title: String = "저녁",
    startsAt: Instant = Instant.parse("2026-12-14T10:00:00Z"),
    phase: AppointmentPhase = AppointmentPhase.UPCOMING,
    isHost: Boolean = true,
    participants: List<Participant> = emptyList(),
) = AppointmentDetail(
    id = id,
    title = title,
    startsAt = startsAt,
    phase = phase,
    isHost = isHost,
    keywords = emptyList(),
    participants = participants,
    recommendations = emptyList(),
)
