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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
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
class ParticipantApiTest {
    @Autowired lateinit var mockMvc: MockMvc

    @Autowired lateinit var users: UserRepository

    @Autowired lateinit var appointments: AppointmentRepository

    @Autowired lateinit var participants: ParticipantRepository

    @Autowired lateinit var keywords: ParticipantKeywordRepository

    @Autowired lateinit var tokenProvider: JwtTokenProvider

    private var nextKakaoId = 40000L

    private fun user(nickname: String) = users.saveAndFlush(User(kakaoId = nextKakaoId++, nickname = nickname))

    private fun bearer(user: User) = "Bearer ${tokenProvider.issue(requireNotNull(user.id))}"

    private fun appointment(
        host: User,
        status: AppointmentStatus = AppointmentStatus.ACTIVE,
    ): Appointment {
        val startsAt = Instant.now().plus(5, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS)
        val saved = appointments.saveAndFlush(Appointment(host = host, title = "저녁", startsAt = startsAt, status = status))
        participants.saveAndFlush(Participant(saved, host))
        return saved
    }

    private fun join(
        appointment: Appointment,
        user: User,
        vararg keyword: String,
    ): Participant {
        val participant = participants.saveAndFlush(Participant(appointment, user))
        keyword.forEach { keywords.saveAndFlush(ParticipantKeyword(participant, it)) }
        return participant
    }

    private fun invite(
        requester: User,
        appointment: Appointment,
        userId: Long?,
    ): ResultActions =
        mockMvc.perform(
            post("/api/v1/appointments/${appointment.id}/participants")
                .header(HttpHeaders.AUTHORIZATION, bearer(requester))
                .contentType(MediaType.APPLICATION_JSON)
                .content(if (userId == null) "{}" else """{"userId":$userId}"""),
        )

    private fun remove(
        requester: User,
        appointment: Appointment,
        userId: Long?,
    ): ResultActions =
        mockMvc.perform(
            delete("/api/v1/appointments/${appointment.id}/participants/$userId").header(HttpHeaders.AUTHORIZATION, bearer(requester)),
        )

    private fun participantUserIds(appointment: Appointment) = participants.findByAppointmentId(requireNotNull(appointment.id)).map { it.user.id }

    // ----- 초대 -----

    @Test
    fun `주선자가 초대하면 201이고 상세에 참여자가 늘어난다`() {
        val host = user("미미")
        val guest = user("보미")
        val appointment = appointment(host)

        invite(host, appointment, guest.id)
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.participants.length()").value(2))
            .andExpect(jsonPath("$.participants[1].userId").value(guest.id))
            .andExpect(jsonPath("$.participants[1].isHost").value(false))
    }

    @Test
    fun `초대받은 사람의 목록에 약속이 나타나고 상세도 볼 수 있다`() {
        val host = user("미미")
        val guest = user("보미")
        val appointment = appointment(host)
        invite(host, appointment, guest.id).andExpect(status().isCreated)

        mockMvc.perform(get("/api/v1/appointments").header(HttpHeaders.AUTHORIZATION, bearer(guest)))
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].invitedCount").value(2))
        mockMvc.perform(get("/api/v1/appointments/${appointment.id}").header(HttpHeaders.AUTHORIZATION, bearer(guest)))
            .andExpect(status().isOk)
    }

    @Test
    fun `주선자가 아닌 참여자가 초대하면 403이고 참여자는 늘지 않는다`() {
        val host = user("미미")
        val guest = user("보미")
        val other = user("제3자")
        val appointment = appointment(host)
        join(appointment, guest)

        invite(guest, appointment, other.id)
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))

        assertEquals(2, participants.findByAppointmentId(appointment.id!!).size)
    }

    @Test
    fun `참여자도 아닌 사람이 초대하면 403이다`() {
        val host = user("미미")
        val appointment = appointment(host)

        invite(user("낯선이"), appointment, user("보미").id).andExpect(status().isForbidden)
    }

    @Test
    fun `없는 사용자를 초대하면 404 USER_NOT_FOUND이다`() {
        val host = user("미미")

        invite(host, appointment(host), 987654321L)
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"))
    }

    @Test
    fun `이미 참여 중인 사람을 다시 초대하면 409 ALREADY_PARTICIPANT이다`() {
        val host = user("미미")
        val guest = user("보미")
        val appointment = appointment(host)
        join(appointment, guest)

        invite(host, appointment, guest.id)
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("ALREADY_PARTICIPANT"))
    }

    @Test
    fun `주선자 본인을 초대해도 409 ALREADY_PARTICIPANT이다`() {
        val host = user("미미")

        invite(host, appointment(host), host.id)
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("ALREADY_PARTICIPANT"))
    }

    @Test
    fun `취소된 약속에는 초대할 수 없다`() {
        val host = user("미미")
        val guest = user("보미")

        invite(host, appointment(host, AppointmentStatus.CANCELED), guest.id)
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("APPOINTMENT_CANCELED"))
    }

    @Test
    fun `없는 약속에 초대하면 404 APPOINTMENT_NOT_FOUND이다`() {
        val host = user("미미")
        val missing = Appointment(host, "없음", Instant.now()).also { it.id = 987654321L }

        invite(host, missing, user("보미").id)
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("APPOINTMENT_NOT_FOUND"))
    }

    @Test
    fun `userId가 없으면 400 INVALID_REQUEST이다`() {
        val host = user("미미")

        invite(host, appointment(host), null)
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    @Test
    fun `로그인하지 않고 초대하면 401이다`() {
        mockMvc.perform(post("/api/v1/appointments/1/participants").contentType(MediaType.APPLICATION_JSON).content("""{"userId":1}"""))
            .andExpect(status().isUnauthorized)
    }

    // ----- 제거·나가기 -----

    @Test
    fun `주선자가 참여자를 내보내면 204이고 그 사람의 키워드도 함께 사라진다`() {
        val host = user("미미")
        val guest = user("보미")
        val appointment = appointment(host)
        join(appointment, guest, "고기", "초밥")

        remove(host, appointment, guest.id).andExpect(status().isNoContent)

        assertEquals(listOf(host.id), participantUserIds(appointment))
        assertEquals(0, keywords.count())
    }

    @Test
    fun `참여자가 스스로 나가면 204이고 그 사람의 목록에서 약속이 사라진다`() {
        val host = user("미미")
        val guest = user("보미")
        val appointment = appointment(host)
        join(appointment, guest)

        remove(guest, appointment, guest.id).andExpect(status().isNoContent)

        mockMvc.perform(get("/api/v1/appointments").header(HttpHeaders.AUTHORIZATION, bearer(guest)))
            .andExpect(jsonPath("$.length()").value(0))
        mockMvc.perform(get("/api/v1/appointments/${appointment.id}").header(HttpHeaders.AUTHORIZATION, bearer(guest)))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `주선자가 아닌 참여자가 다른 참여자를 내보내면 403이다`() {
        val host = user("미미")
        val guest = user("보미")
        val other = user("제3자")
        val appointment = appointment(host)
        join(appointment, guest)
        join(appointment, other)

        remove(guest, appointment, other.id)
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))

        assertEquals(3, participants.findByAppointmentId(appointment.id!!).size)
    }

    @Test
    fun `주선자는 나갈 수 없다`() {
        val host = user("미미")
        val appointment = appointment(host)

        remove(host, appointment, host.id)
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("HOST_CANNOT_LEAVE"))

        assertEquals(listOf(host.id), participantUserIds(appointment))
    }

    @Test
    fun `참여자가 아닌 사람을 내보내려 하면 404 PARTICIPANT_NOT_FOUND이다`() {
        val host = user("미미")
        val stranger = user("낯선이")

        remove(host, appointment(host), stranger.id)
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("PARTICIPANT_NOT_FOUND"))
    }

    @Test
    fun `취소된 약속에서도 참여자는 나갈 수 있다`() {
        val host = user("미미")
        val guest = user("보미")
        val appointment = appointment(host, AppointmentStatus.CANCELED)
        join(appointment, guest)

        remove(guest, appointment, guest.id).andExpect(status().isNoContent)

        assertEquals(listOf(host.id), participantUserIds(appointment))
    }

    @Test
    fun `참여자가 아닌 사람이 제거를 요청하면 403이다`() {
        val host = user("미미")
        val guest = user("보미")
        val appointment = appointment(host)
        join(appointment, guest)

        remove(user("낯선이"), appointment, guest.id).andExpect(status().isForbidden)
    }

    @Test
    fun `로그인하지 않고 제거하면 401이다`() {
        mockMvc.perform(delete("/api/v1/appointments/1/participants/2")).andExpect(status().isUnauthorized)
    }

    private fun joinByCode(
        user: User,
        code: String,
    ): ResultActions =
        mockMvc.perform(
            post("/api/v1/appointments/join")
                .header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"code":"$code"}"""),
        )

    @Test
    fun `초대 코드로 들어오면 참여자가 되고 같은 링크를 또 눌러도 성공한다`() {
        val host = user("주선자")
        val guest = user("손님")
        val a = appointment(host)

        joinByCode(guest, a.inviteCode)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(a.id))
            .andExpect(jsonPath("$.participants.length()").value(2))
        joinByCode(guest, a.inviteCode)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.participants.length()").value(2))
    }

    @Test
    fun `없는 초대 코드는 404 INVITE_CODE_NOT_FOUND이다`() {
        joinByCode(user("손님"), "nope").andExpect(status().isNotFound).andExpect(jsonPath("$.code").value("INVITE_CODE_NOT_FOUND"))
    }

    @Test
    fun `취소된 약속에는 들어올 수 없다`() {
        val a = appointment(user("주선자"), AppointmentStatus.CANCELED)

        joinByCode(user("손님"), a.inviteCode).andExpect(status().isConflict).andExpect(jsonPath("$.code").value("APPOINTMENT_CANCELED"))
    }

    @Test
    fun `상세 응답에 초대 코드가 들어 있다`() {
        val host = user("주선자")
        val a = appointment(host)

        mockMvc.perform(get("/api/v1/appointments/${a.id}").header(HttpHeaders.AUTHORIZATION, bearer(host)))
            .andExpect(jsonPath("$.inviteCode").value(a.inviteCode))
    }
}
