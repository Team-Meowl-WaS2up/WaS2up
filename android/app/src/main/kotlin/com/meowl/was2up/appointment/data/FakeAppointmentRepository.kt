package com.meowl.was2up.appointment.data

import com.meowl.was2up.appointment.domain.AppointmentDetail
import com.meowl.was2up.appointment.domain.AppointmentFilter
import com.meowl.was2up.appointment.domain.AppointmentNotFoundException
import com.meowl.was2up.appointment.domain.AppointmentPhase
import com.meowl.was2up.appointment.domain.AppointmentRepository
import com.meowl.was2up.appointment.domain.AppointmentSummary
import com.meowl.was2up.appointment.domain.Participant
import com.meowl.was2up.appointment.domain.RecommendedStation
import com.meowl.was2up.appointment.domain.StartPoint
import kotlinx.coroutines.delay
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

/**
 * 앱 네트워크 계층(E3)이 준비되기 전까지 쓰는 가짜 데이터. 서버 응답과 같은 규칙(필터, 정렬, 상태 계산)을 흉내 낸다.
 * 시각은 현재 기준 상대값이라 언제 실행해도 예정·지난 약속이 섞여 보인다. 서버 연결 PR에서 이 파일을 지운다.
 */
class FakeAppointmentRepository @Inject constructor(clock: Clock) : AppointmentRepository {

    private val now: Instant = clock.instant()
    private val details: List<AppointmentDetail> = sampleDetails(now)

    override suspend fun getAppointments(filter: AppointmentFilter): List<AppointmentSummary> {
        delay(FAKE_LATENCY_MS)
        val summaries = details.map { it.toSummary() }
        return when (filter) {
            AppointmentFilter.UPCOMING ->
                summaries.filter { it.phase == AppointmentPhase.UPCOMING }.sortedBy { it.startsAt }
            AppointmentFilter.PAST ->
                summaries.filter { it.phase != AppointmentPhase.UPCOMING }.sortedByDescending { it.startsAt }
        }
    }

    override suspend fun getAppointment(id: Long): AppointmentDetail {
        delay(FAKE_LATENCY_MS)
        return details.firstOrNull { it.id == id } ?: throw AppointmentNotFoundException(id)
    }

    private fun AppointmentDetail.toSummary() = AppointmentSummary(
        id = id,
        title = title,
        startsAt = startsAt,
        phase = phase,
        keywords = keywords,
        participantCount = participants.size,
        hostNickname = participants.firstOrNull { it.isHost }?.nickname,
    )

    private companion object {
        const val FAKE_LATENCY_MS = 400L

        fun participant(id: Long, nickname: String, isHost: Boolean = false, start: StartPoint? = null, vararg keywords: String) =
            Participant(userId = id, nickname = nickname, isHost = isHost, start = start, keywords = keywords.toList())

        fun detail(
            id: Long,
            title: String,
            startsAt: Instant,
            phase: AppointmentPhase,
            isHost: Boolean,
            participants: List<Participant>,
            stations: List<String> = emptyList(),
        ) = AppointmentDetail(
            id = id,
            title = title,
            startsAt = startsAt,
            phase = phase,
            isHost = isHost,
            keywords = participants.flatMap { it.keywords }.distinct().sorted(),
            participants = participants,
            recommendations = stations.mapIndexed { index, name -> RecommendedStation(rank = index + 1, stationName = name) },
        )

        val SCHOOL = StartPoint(label = "학교", address = "서울 동작구 흑석로 84", lat = 37.5048, lng = 126.9570)

        fun sampleDetails(now: Instant): List<AppointmentDetail> = listOf(
            detail(
                id = 1,
                title = "종강 파티",
                startsAt = now + Duration.ofDays(2).plusHours(3),
                phase = AppointmentPhase.UPCOMING,
                isHost = true,
                participants = listOf(
                    participant(1, "예슬", isHost = true, start = SCHOOL, "고기", "이자카야"),
                    participant(2, "은송", false, null, "고기"),
                    participant(3, "서영", false, null, "파스타"),
                    participant(4, "민지"),
                ),
                stations = listOf("합정역", "홍대입구역", "신촌역"),
            ),
            detail(
                id = 2,
                title = "팀플 회의",
                startsAt = now + Duration.ofDays(5),
                phase = AppointmentPhase.UPCOMING,
                isHost = false,
                participants = listOf(
                    participant(3, "서영", isHost = true),
                    participant(1, "예슬", false, SCHOOL, "카페"),
                    participant(2, "은송"),
                ),
            ),
            detail(
                id = 3,
                title = "고등학교 동창 모임",
                startsAt = now + Duration.ofDays(9),
                phase = AppointmentPhase.UPCOMING,
                isHost = true,
                participants = listOf(participant(1, "예슬", isHost = true)),
            ),
            detail(
                id = 4,
                title = "스터디 뒤풀이",
                startsAt = now + Duration.ofDays(4),
                phase = AppointmentPhase.CANCELED,
                isHost = false,
                participants = listOf(participant(2, "은송", isHost = true), participant(1, "예슬")),
            ),
            detail(
                id = 5,
                title = "중간고사 끝 맛집 탐방",
                startsAt = now - Duration.ofDays(20),
                phase = AppointmentPhase.PAST,
                isHost = false,
                participants = listOf(
                    participant(4, "민지", true, null, "초밥"),
                    participant(1, "예슬", false, null, "초밥", "라멘"),
                    participant(3, "서영"),
                ),
                stations = listOf("건대입구역"),
            ),
        )
    }
}
