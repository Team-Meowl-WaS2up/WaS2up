package com.meowl.was2up.appointment.data

import com.meowl.was2up.appointment.domain.Appointment
import com.meowl.was2up.appointment.domain.AppointmentNotFoundException
import com.meowl.was2up.appointment.domain.AppointmentRepository
import com.meowl.was2up.appointment.domain.AppointmentStatus
import com.meowl.was2up.appointment.domain.Participant
import kotlinx.coroutines.delay
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

/**
 * 서버 약속 API(S4)가 준비되기 전까지 쓰는 가짜 데이터. 시각은 현재 기준 상대값이라 언제 실행해도 예정·지난 약속이 섞여 보인다.
 * 서버 연결 PR에서 실제 구현으로 바꾸고 이 파일을 지운다.
 */
class FakeAppointmentRepository @Inject constructor(clock: Clock) : AppointmentRepository {

    private val appointments: List<Appointment> = sampleAppointments(clock.instant())

    override suspend fun getAppointments(): List<Appointment> {
        delay(FAKE_LATENCY_MS)
        return appointments
    }

    override suspend fun getAppointment(id: Long): Appointment {
        delay(FAKE_LATENCY_MS)
        return appointments.firstOrNull { it.id == id } ?: throw AppointmentNotFoundException(id)
    }

    private companion object {
        const val FAKE_LATENCY_MS = 400L

        val ME = Participant(userId = 1, nickname = "예슬", isHost = false)
        val EUNSONG = Participant(userId = 2, nickname = "은송", isHost = false)
        val SEOYEONG = Participant(userId = 3, nickname = "서영", isHost = false)
        val MINJI = Participant(userId = 4, nickname = "민지", isHost = false)

        fun sampleAppointments(now: Instant): List<Appointment> = listOf(
            Appointment(
                id = 1,
                title = "종강 파티",
                startsAt = now + Duration.ofDays(2).plusHours(3),
                status = AppointmentStatus.ACTIVE,
                isHost = true,
                participants = listOf(ME.copy(isHost = true), EUNSONG, SEOYEONG, MINJI),
                recommendedStation = "합정역",
            ),
            Appointment(
                id = 2,
                title = "팀플 회의",
                startsAt = now + Duration.ofDays(5),
                status = AppointmentStatus.ACTIVE,
                isHost = false,
                participants = listOf(SEOYEONG.copy(isHost = true), ME, EUNSONG),
            ),
            Appointment(
                id = 3,
                title = "고등학교 동창 모임",
                startsAt = now + Duration.ofDays(9),
                status = AppointmentStatus.ACTIVE,
                isHost = true,
                participants = listOf(ME.copy(isHost = true)),
            ),
            Appointment(
                id = 4,
                title = "스터디 뒤풀이",
                startsAt = now + Duration.ofDays(4),
                status = AppointmentStatus.CANCELED,
                isHost = false,
                participants = listOf(EUNSONG.copy(isHost = true), ME),
            ),
            Appointment(
                id = 5,
                title = "중간고사 끝 맛집 탐방",
                startsAt = now - Duration.ofDays(20),
                status = AppointmentStatus.ACTIVE,
                isHost = false,
                participants = listOf(MINJI.copy(isHost = true), ME, SEOYEONG),
                recommendedStation = "건대입구역",
            ),
        )
    }
}
