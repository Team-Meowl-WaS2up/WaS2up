package com.meowl.was2up

import com.meowl.was2up.appointment.entity.Appointment
import com.meowl.was2up.appointment.entity.Participant
import com.meowl.was2up.appointment.repository.AppointmentRepository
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
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.test.assertEquals

/** 모든 약속 API의 권한을 한 표로 점검한다(NFR-05). 새 API를 만들면 여기에 한 줄을 추가한다. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig::class)
@Transactional
class PermissionApiTest {
    @Autowired lateinit var mockMvc: MockMvc

    @Autowired lateinit var users: UserRepository

    @Autowired lateinit var appointments: AppointmentRepository

    @Autowired lateinit var participants: ParticipantRepository

    @Autowired lateinit var tokenProvider: JwtTokenProvider

    private data class Endpoint(
        val method: HttpMethod,
        val path: String,
        val body: String? = null,
        val hostOnly: Boolean = false,
    )

    private var nextKakaoId = 90000L

    private fun user(nickname: String) = users.saveAndFlush(User(kakaoId = nextKakaoId++, nickname = nickname))

    private fun bearer(user: User) = "Bearer ${tokenProvider.issue(requireNotNull(user.id))}"

    private fun endpoints(
        appointmentId: Long,
        hostId: Long,
    ): List<Endpoint> {
        val base = "/api/v1/appointments/$appointmentId"
        val items =
            """{"items":[{"rank":1,"stationName":"사당역","stationLat":37.4,"stationLng":126.9,""" +
                """"maxDistanceM":1,"gapM":0,"matchedCount":0,"score":0.5}]}"""
        return listOf(
            Endpoint(HttpMethod.GET, base),
            Endpoint(HttpMethod.PATCH, base, """{"title":"새 이름"}""", hostOnly = true),
            Endpoint(HttpMethod.POST, "$base/cancel", hostOnly = true),
            Endpoint(HttpMethod.DELETE, base, hostOnly = true),
            Endpoint(HttpMethod.POST, "$base/participants", """{"userId":$hostId}""", hostOnly = true),
            Endpoint(HttpMethod.DELETE, "$base/participants/$hostId"),
            Endpoint(HttpMethod.PUT, "$base/participants/me", """{"keywords":[]}"""),
            Endpoint(HttpMethod.PUT, "$base/recommendations", items),
        )
    }

    private fun statusOf(
        endpoint: Endpoint,
        authorization: String?,
    ): Int {
        val builder = request(endpoint.method, endpoint.path)
        authorization?.let { builder.header(HttpHeaders.AUTHORIZATION, it) }
        endpoint.body?.let { builder.contentType(MediaType.APPLICATION_JSON).content(it) }
        return mockMvc.perform(builder).andReturn().response.status
    }

    private fun appointment(host: User): Appointment {
        val startsAt = Instant.now().plus(5, ChronoUnit.DAYS)
        val saved = appointments.saveAndFlush(Appointment(host = host, title = "저녁", startsAt = startsAt))
        participants.saveAndFlush(Participant(saved, host))
        return saved
    }

    @Test
    fun `참여자가 아니면 모든 약속 API가 403이다`() {
        val host = user("미미")
        val appointment = appointment(host)
        val stranger = bearer(user("낯선이"))

        endpoints(appointment.id!!, host.id!!).forEach {
            assertEquals(403, statusOf(it, stranger), "${it.method} ${it.path}")
        }
    }

    @Test
    fun `주선자 전용 API는 일반 참여자에게 403이다`() {
        val host = user("미미")
        val appointment = appointment(host)
        val guest = user("보미")
        participants.saveAndFlush(Participant(appointment, guest))

        endpoints(appointment.id!!, host.id!!).filter { it.hostOnly }.forEach {
            assertEquals(403, statusOf(it, bearer(guest)), "${it.method} ${it.path}")
        }
    }

    @Test
    fun `로그인하지 않으면 모든 보호된 API가 401이다`() {
        val others =
            listOf(
                Endpoint(HttpMethod.GET, "/api/v1/appointments"),
                Endpoint(HttpMethod.POST, "/api/v1/appointments", "{}"),
                Endpoint(HttpMethod.GET, "/api/v1/users?email=a@b.c"),
                Endpoint(HttpMethod.GET, "/api/v1/users/me"),
                Endpoint(HttpMethod.PUT, "/api/v1/users/me", "{}"),
                Endpoint(HttpMethod.DELETE, "/api/v1/users/me"),
            )

        (endpoints(1L, 1L) + others).forEach {
            assertEquals(401, statusOf(it, null), "${it.method} ${it.path}")
        }
    }
}
