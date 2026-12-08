package com.meowl.was2up.appointment.controller

import com.meowl.was2up.TestcontainersConfig
import com.meowl.was2up.appointment.entity.Appointment
import com.meowl.was2up.appointment.entity.AppointmentStatus
import com.meowl.was2up.appointment.entity.Participant
import com.meowl.was2up.appointment.entity.ParticipantKeyword
import com.meowl.was2up.appointment.repository.AppointmentRepository
import com.meowl.was2up.appointment.repository.ParticipantKeywordRepository
import com.meowl.was2up.appointment.repository.ParticipantRepository
import com.meowl.was2up.auth.service.JwtTokenProvider
import com.meowl.was2up.user.entity.User
import com.meowl.was2up.user.repository.UserRepository
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.test.assertEquals

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig::class)
@Transactional
class AppointmentEditApiTest {
    @Autowired lateinit var mockMvc: MockMvc

    @Autowired lateinit var users: UserRepository

    @Autowired lateinit var appointments: AppointmentRepository

    @Autowired lateinit var participants: ParticipantRepository

    @Autowired lateinit var keywords: ParticipantKeywordRepository

    @Autowired lateinit var tokenProvider: JwtTokenProvider

    private var nextKakaoId = 20000L

    private fun user(nickname: String) = users.saveAndFlush(User(kakaoId = nextKakaoId++, nickname = nickname))

    private fun bearer(user: User) = "Bearer ${tokenProvider.issue(requireNotNull(user.id))}"

    private fun inDays(days: Long): Instant = Instant.now().plus(days, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS)

    private fun appointment(
        host: User,
        title: String = "주말 저녁",
        startsAt: Instant = inDays(5),
        status: AppointmentStatus = AppointmentStatus.ACTIVE,
    ): Appointment {
        val saved = appointments.saveAndFlush(Appointment(host = host, title = title, startsAt = startsAt, status = status))
        participants.saveAndFlush(Participant(saved, host))
        return saved
    }

    private fun patchRequest(
        user: User,
        id: Long,
        json: String,
    ): ResultActions =
        mockMvc.perform(
            patch("/api/v1/appointments/$id")
                .header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json),
        )

    private fun cancelRequest(
        user: User,
        id: Long,
    ): ResultActions = mockMvc.perform(post("/api/v1/appointments/$id/cancel").header(HttpHeaders.AUTHORIZATION, bearer(user)))

    // ----- 수정 -----

    @Test
    fun `주선자가 이름만 보내면 이름만 바뀌고 시각은 그대로이다`() {
        val host = user("미미")
        val original = inDays(5)
        val appointment = appointment(host, startsAt = original)

        patchRequest(host, appointment.id!!, """{"title":"  새 이름  "}""")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.title").value("새 이름"))
            .andExpect(jsonPath("$.startsAt").value(original.toString()))
    }

    @Test
    fun `주선자가 시각만 보내면 시각만 바뀐다`() {
        val host = user("미미")
        val appointment = appointment(host)
        val changed = inDays(9)

        patchRequest(host, appointment.id!!, """{"startsAt":"$changed"}""")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.title").value("주말 저녁"))
            .andExpect(jsonPath("$.startsAt").value(changed.toString()))
            .andExpect(jsonPath("$.status").value("UPCOMING"))
    }

    @Test
    fun `이름과 시각을 한 번에 바꿀 수 있다`() {
        val host = user("미미")
        val appointment = appointment(host)
        val changed = inDays(9)

        patchRequest(host, appointment.id!!, """{"title":"점심","startsAt":"$changed"}""")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.title").value("점심"))
            .andExpect(jsonPath("$.startsAt").value(changed.toString()))
    }

    @Test
    fun `참여자인 주선자가 아닌 사람이 수정하면 403이고 내용은 그대로이다`() {
        val host = user("미미")
        val guest = user("보미")
        val appointment = appointment(host)
        participants.saveAndFlush(Participant(appointment, guest))

        patchRequest(guest, appointment.id!!, """{"title":"바꿔 버리기"}""")
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))

        assertEquals("주말 저녁", appointments.findById(appointment.id!!).get().title)
    }

    @Test
    fun `참여자도 아닌 사람이 수정하면 403이다`() {
        val appointment = appointment(user("미미"))

        patchRequest(user("낯선이"), appointment.id!!, """{"title":"바꿔 버리기"}""")
            .andExpect(status().isForbidden)
    }

    @Test
    fun `없는 약속을 수정하면 404 APPOINTMENT_NOT_FOUND이다`() {
        patchRequest(user("미미"), 987654321L, """{"title":"점심"}""")
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("APPOINTMENT_NOT_FOUND"))
    }

    @Test
    fun `수정할 항목이 하나도 없으면 400이다`() {
        val host = user("미미")

        patchRequest(host, appointment(host).id!!, "{}")
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    @Test
    fun `이름을 공백으로 바꾸려 하면 400이다`() {
        val host = user("미미")

        patchRequest(host, appointment(host).id!!, """{"title":"   "}""")
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    @Test
    fun `이름이 100자를 넘으면 400이다`() {
        val host = user("미미")

        patchRequest(host, appointment(host).id!!, """{"title":"${"가".repeat(101)}"}""")
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `이미 지난 시각으로 바꾸려 하면 400이다`() {
        val host = user("미미")

        patchRequest(host, appointment(host).id!!, """{"startsAt":"${inDays(-1)}"}""")
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    @Test
    fun `취소된 약속을 수정하면 409 APPOINTMENT_CANCELED이다`() {
        val host = user("미미")
        val appointment = appointment(host, status = AppointmentStatus.CANCELED)

        patchRequest(host, appointment.id!!, """{"title":"점심"}""")
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("APPOINTMENT_CANCELED"))
    }

    @Test
    fun `로그인하지 않고 수정하면 401이다`() {
        mockMvc.perform(patch("/api/v1/appointments/1").contentType(MediaType.APPLICATION_JSON).content("""{"title":"점심"}"""))
            .andExpect(status().isUnauthorized)
    }

    // ----- 취소 -----

    @Test
    fun `주선자가 취소하면 CANCELED가 되고 참여자와 키워드는 그대로 남는다`() {
        val host = user("미미")
        val guest = user("보미")
        val appointment = appointment(host)
        val guestParticipant = participants.saveAndFlush(Participant(appointment, guest))
        keywords.saveAndFlush(ParticipantKeyword(guestParticipant, "고기"))

        cancelRequest(host, appointment.id!!)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("CANCELED"))
            .andExpect(jsonPath("$.participants.length()").value(2))
            .andExpect(jsonPath("$.keywords[0]").value("고기"))

        assertEquals(AppointmentStatus.CANCELED, appointments.findById(appointment.id!!).get().status)
        assertEquals(2, participants.findByAppointmentId(appointment.id!!).size)
    }

    @Test
    fun `취소된 약속은 다른 참여자의 상세에서도 CANCELED로 보이고 목록은 past로 옮겨진다`() {
        val host = user("미미")
        val guest = user("보미")
        val appointment = appointment(host)
        participants.saveAndFlush(Participant(appointment, guest))
        cancelRequest(host, appointment.id!!).andExpect(status().isOk)

        mockMvc.perform(get("/api/v1/appointments/${appointment.id}").header(HttpHeaders.AUTHORIZATION, bearer(guest)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("CANCELED"))
        mockMvc.perform(get("/api/v1/appointments?filter=upcoming").header(HttpHeaders.AUTHORIZATION, bearer(guest)))
            .andExpect(jsonPath("$.length()").value(0))
        mockMvc.perform(get("/api/v1/appointments?filter=past").header(HttpHeaders.AUTHORIZATION, bearer(guest)))
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].status").value("CANCELED"))
    }

    @Test
    fun `주선자가 아닌 참여자가 취소하면 403이고 약속은 그대로이다`() {
        val host = user("미미")
        val guest = user("보미")
        val appointment = appointment(host)
        participants.saveAndFlush(Participant(appointment, guest))

        cancelRequest(guest, appointment.id!!)
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))

        assertEquals(AppointmentStatus.ACTIVE, appointments.findById(appointment.id!!).get().status)
    }

    @Test
    fun `이미 취소한 약속을 다시 취소하면 409 APPOINTMENT_CANCELED이다`() {
        val host = user("미미")
        val appointment = appointment(host, status = AppointmentStatus.CANCELED)

        cancelRequest(host, appointment.id!!)
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("APPOINTMENT_CANCELED"))
    }

    @Test
    fun `없는 약속을 취소하면 404이다`() {
        cancelRequest(user("미미"), 987654321L)
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("APPOINTMENT_NOT_FOUND"))
    }

    @Test
    fun `로그인하지 않고 취소하면 401이다`() {
        mockMvc.perform(post("/api/v1/appointments/1/cancel")).andExpect(status().isUnauthorized)
    }
}
