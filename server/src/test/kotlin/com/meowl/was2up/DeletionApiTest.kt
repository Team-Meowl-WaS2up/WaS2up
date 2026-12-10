package com.meowl.was2up

import com.meowl.was2up.appointment.entity.Appointment
import com.meowl.was2up.appointment.entity.AppointmentStatus
import com.meowl.was2up.appointment.entity.Participant
import com.meowl.was2up.appointment.entity.ParticipantKeyword
import com.meowl.was2up.appointment.repository.AppointmentRepository
import com.meowl.was2up.appointment.repository.ParticipantKeywordRepository
import com.meowl.was2up.appointment.repository.ParticipantRepository
import com.meowl.was2up.auth.service.JwtTokenProvider
import com.meowl.was2up.recommendation.entity.Recommendation
import com.meowl.was2up.recommendation.repository.RecommendationRepository
import com.meowl.was2up.user.entity.User
import com.meowl.was2up.user.repository.UserRepository
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 약속 삭제(FR-A-06)와 회원 탈퇴(FR-U-05). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig::class)
@Transactional
class DeletionApiTest {
    @Autowired lateinit var mockMvc: MockMvc

    @Autowired lateinit var users: UserRepository

    @Autowired lateinit var appointments: AppointmentRepository

    @Autowired lateinit var participants: ParticipantRepository

    @Autowired lateinit var keywords: ParticipantKeywordRepository

    @Autowired lateinit var recommendations: RecommendationRepository

    @Autowired lateinit var tokenProvider: JwtTokenProvider

    private var nextKakaoId = 80000L

    private fun user(nickname: String) = users.saveAndFlush(User(kakaoId = nextKakaoId++, nickname = nickname))

    private fun bearer(user: User) = "Bearer ${tokenProvider.issue(requireNotNull(user.id))}"

    private fun future() = Instant.now().plus(5, ChronoUnit.DAYS)

    private fun past() = Instant.now().minus(1, ChronoUnit.DAYS)

    private fun appointment(
        host: User,
        startsAt: Instant = future(),
        status: AppointmentStatus = AppointmentStatus.ACTIVE,
    ): Appointment {
        val saved = appointments.saveAndFlush(Appointment(host = host, title = "저녁", startsAt = startsAt, status = status))
        join(saved, host)
        return saved
    }

    private fun join(
        appointment: Appointment,
        user: User,
    ): Participant {
        val participant = participants.saveAndFlush(Participant(appointment, user))
        keywords.saveAndFlush(ParticipantKeyword(participant, "초밥"))
        return participant
    }

    private fun recommend(appointment: Appointment) =
        recommendations.saveAndFlush(
            Recommendation(
                appointment = appointment,
                rank = 1,
                stationName = "사당역",
                stationLat = 37.47,
                stationLng = 126.98,
                maxDistanceM = 100.0,
                gapM = 10.0,
                matchedCount = 1,
                score = 0.5,
            ),
        )

    private fun deleteAppointment(
        user: User,
        id: Long,
    ): ResultActions = mockMvc.perform(delete("/api/v1/appointments/$id").header(HttpHeaders.AUTHORIZATION, bearer(user)))

    private fun withdraw(user: User): ResultActions =
        mockMvc.perform(delete("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(user)))

    // ----- 약속 삭제 -----

    @Test
    fun `취소된 약속을 삭제하면 참여자 키워드 추천까지 사라진다`() {
        val host = user("미미")
        val appointment = appointment(host, status = AppointmentStatus.CANCELED)
        val guest = join(appointment, user("보미"))
        recommend(appointment)
        val id = appointment.id!!

        deleteAppointment(host, id).andExpect(status().isNoContent)

        assertFalse(appointments.existsById(id))
        assertTrue(participants.findByAppointmentId(id).isEmpty())
        assertTrue(keywords.findByParticipantId(guest.id!!).isEmpty())
        assertTrue(recommendations.findByAppointmentIdOrderByRank(id).isEmpty())
    }

    @Test
    fun `지난 약속은 삭제할 수 있고 다른 약속은 그대로이다`() {
        val host = user("미미")
        val old = appointment(host, startsAt = past())
        val other = appointment(host)

        deleteAppointment(host, old.id!!).andExpect(status().isNoContent)

        assertTrue(appointments.existsById(other.id!!))
        assertEquals(1, participants.findByAppointmentId(other.id!!).size)
    }

    @Test
    fun `진행 예정인 약속은 409이고 남아 있다`() {
        val host = user("미미")
        val appointment = appointment(host)

        deleteAppointment(host, appointment.id!!)
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("APPOINTMENT_NOT_DELETABLE"))

        assertTrue(appointments.existsById(appointment.id!!))
    }

    @Test
    fun `주선자가 아닌 참여자는 삭제할 수 없다`() {
        val appointment = appointment(user("미미"), status = AppointmentStatus.CANCELED)
        val guest = user("보미")
        join(appointment, guest)

        deleteAppointment(guest, appointment.id!!).andExpect(status().isForbidden)

        assertTrue(appointments.existsById(appointment.id!!))
    }

    @Test
    fun `없는 약속을 삭제하면 404이다`() {
        deleteAppointment(user("미미"), 987654321L)
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("APPOINTMENT_NOT_FOUND"))
    }

    // ----- 회원 탈퇴 -----

    @Test
    fun `탈퇴하면 주선한 약속은 통째로 사라지고 다른 약속에서는 내 참여만 사라진다`() {
        val leaver = user("미미")
        val friend = user("보미")
        val hosted = appointment(leaver)
        join(hosted, friend)
        recommend(hosted)
        val joined = appointment(friend)
        val myParticipation = join(joined, leaver)
        val leaverId = leaver.id!!

        withdraw(leaver).andExpect(status().isNoContent)

        assertFalse(users.existsById(leaverId))
        assertFalse(appointments.existsById(hosted.id!!))
        assertTrue(recommendations.findByAppointmentIdOrderByRank(hosted.id!!).isEmpty())
        assertTrue(appointments.existsById(joined.id!!))
        assertEquals(listOf(friend.id), participants.findWithUserByAppointmentId(joined.id!!).map { it.user.id })
        assertTrue(keywords.findByParticipantId(myParticipation.id!!).isEmpty())
        assertTrue(users.existsById(friend.id!!))
    }

    @Test
    fun `탈퇴한 사용자의 토큰은 모든 API에서 401이다`() {
        val leaver = user("미미")
        val token = bearer(leaver)
        withdraw(leaver).andExpect(status().isNoContent)

        listOf("/api/v1/users/me", "/api/v1/users?email=a@b.c", "/api/v1/appointments").forEach { path ->
            mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isUnauthorized)
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
        }
    }

    @Test
    fun `탈퇴하면 같은 카카오 계정과 닉네임을 다시 쓸 수 있다`() {
        val leaver = user("미미")
        val kakaoId = leaver.kakaoId

        withdraw(leaver).andExpect(status().isNoContent)

        assertEquals(null, users.findByKakaoId(kakaoId))
        assertFalse(users.existsById(requireNotNull(leaver.id)))
    }
}
