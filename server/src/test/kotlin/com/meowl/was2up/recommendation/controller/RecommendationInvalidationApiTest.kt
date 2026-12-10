package com.meowl.was2up.recommendation.controller

import com.meowl.was2up.TestcontainersConfig
import com.meowl.was2up.appointment.entity.Appointment
import com.meowl.was2up.appointment.entity.Participant
import com.meowl.was2up.appointment.repository.AppointmentRepository
import com.meowl.was2up.appointment.repository.ParticipantRepository
import com.meowl.was2up.auth.service.JwtTokenProvider
import com.meowl.was2up.recommendation.repository.RecommendationRepository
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.temporal.ChronoUnit

/** 출발지·키워드·참여자가 달라지면 낡은 추천(과 그 순위로 정한 약속 장소)이 비워진다. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig::class)
@Transactional
class RecommendationInvalidationApiTest {
    @Autowired lateinit var mockMvc: MockMvc

    @Autowired lateinit var users: UserRepository

    @Autowired lateinit var appointments: AppointmentRepository

    @Autowired lateinit var participants: ParticipantRepository

    @Autowired lateinit var recommendations: RecommendationRepository

    @Autowired lateinit var tokenProvider: JwtTokenProvider

    private var nextKakaoId = 91000L

    private fun user(nickname: String) = users.saveAndFlush(User(kakaoId = nextKakaoId++, nickname = nickname))

    private fun bearer(user: User) = "Bearer ${tokenProvider.issue(requireNotNull(user.id))}"

    private val item =
        """{"rank":1,"stationName":"사당역","stationLat":37.47,"stationLng":126.98,"maxDistanceM":4000.0,""" +
            """"gapM":500.0,"matchedCount":5,"score":0.8,"restaurants":[]}"""

    private fun setup(): Pair<User, Appointment> {
        val host = user("주선자")
        val a =
            appointments.saveAndFlush(
                Appointment(host = host, title = "저녁", startsAt = Instant.now().plus(5, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS)),
            )
        participants.saveAndFlush(Participant(a, host))
        mockMvc.perform(
            put("/api/v1/appointments/${a.id}/recommendations")
                .header(HttpHeaders.AUTHORIZATION, bearer(host)).contentType(MediaType.APPLICATION_JSON)
                .content("""{"items":[$item]}"""),
        ).andExpect(status().isOk)
        mockMvc.perform(put("/api/v1/appointments/${a.id}/place").header(HttpHeaders.AUTHORIZATION, bearer(host)).contentType(MediaType.APPLICATION_JSON).content("""{"rank":1}"""))
            .andExpect(status().isOk)
        return host to a
    }

    private fun mine(
        user: User,
        a: Appointment,
        body: String,
    ) = mockMvc.perform(
        put("/api/v1/appointments/${a.id}/participants/me")
            .header(HttpHeaders.AUTHORIZATION, bearer(user)).contentType(MediaType.APPLICATION_JSON).content(body),
    )

    private fun hasRecs(a: Appointment) = recommendations.findByAppointmentIdOrderByRank(a.id!!).isNotEmpty()

    @Test
    fun `출발지를 바꾸면 저장된 추천과 정한 약속 장소가 비워진다`() {
        val (host, a) = setup()

        mine(host, a, """{"startLat":37.5,"startLng":127.0,"keywords":[]}""")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.recommendations.length()").value(0))
            .andExpect(jsonPath("$.confirmedStation").doesNotExist())

        assert(!hasRecs(a))
    }

    @Test
    fun `같은 출발지와 키워드를 다시 저장하면 추천이 그대로이다`() {
        val (host, a) = setup()
        mine(host, a, """{"startLat":37.5,"startLng":127.0,"keywords":["초밥"]}""").andExpect(status().isOk)
        // 위에서 비워졌으니 다시 저장해 두고 같은 값을 한 번 더 보낸다.
        mockMvc.perform(
            put("/api/v1/appointments/${a.id}/recommendations")
                .header(HttpHeaders.AUTHORIZATION, bearer(host)).contentType(MediaType.APPLICATION_JSON)
                .content("""{"items":[$item]}"""),
        ).andExpect(status().isOk)

        mine(host, a, """{"startLat":37.5,"startLng":127.0,"keywords":["초밥"]}""").andExpect(status().isOk)

        assert(hasRecs(a))
    }

    @Test
    fun `키워드를 바꾸면 추천이 비워진다`() {
        val (host, a) = setup()

        mine(host, a, """{"keywords":["삼겹살"]}""").andExpect(status().isOk)

        assert(!hasRecs(a))
    }

    @Test
    fun `참여자를 초대하거나 내보내면 추천이 비워진다`() {
        val (host, a) = setup()
        val friend = user("친구")

        mockMvc.perform(
            post("/api/v1/appointments/${a.id}/participants")
                .header(HttpHeaders.AUTHORIZATION, bearer(host)).contentType(MediaType.APPLICATION_JSON)
                .content("""{"userId":${friend.id}}"""),
        ).andExpect(status().isCreated)
        assert(!hasRecs(a))

        mockMvc.perform(
            put("/api/v1/appointments/${a.id}/recommendations")
                .header(HttpHeaders.AUTHORIZATION, bearer(host)).contentType(MediaType.APPLICATION_JSON)
                .content("""{"items":[$item]}"""),
        ).andExpect(status().isOk)
        mockMvc.perform(delete("/api/v1/appointments/${a.id}/participants/${friend.id}").header(HttpHeaders.AUTHORIZATION, bearer(host)))
            .andExpect(status().isNoContent)
        assert(!hasRecs(a))
    }
}
