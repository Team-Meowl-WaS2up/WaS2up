package com.meowl.was2up.recommendation.controller

import com.meowl.was2up.TestcontainersConfig
import com.meowl.was2up.appointment.entity.Appointment
import com.meowl.was2up.appointment.entity.AppointmentStatus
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
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.temporal.ChronoUnit

/** 지도에서 고른 약속 식당 정하기와 해제. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig::class)
@Transactional
class ConfirmRestaurantApiTest {
    @Autowired lateinit var mockMvc: MockMvc

    @Autowired lateinit var users: UserRepository

    @Autowired lateinit var appointments: AppointmentRepository

    @Autowired lateinit var participants: ParticipantRepository

    @Autowired lateinit var tokenProvider: JwtTokenProvider

    private var nextKakaoId = 81000L

    private fun user(nickname: String) = users.saveAndFlush(User(kakaoId = nextKakaoId++, nickname = nickname))

    private fun bearer(user: User) = "Bearer ${tokenProvider.issue(requireNotNull(user.id))}"

    private fun appointment(
        host: User,
        status: AppointmentStatus = AppointmentStatus.ACTIVE,
        startsAt: Instant = Instant.now().plus(5, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS),
    ): Appointment {
        val saved = appointments.saveAndFlush(Appointment(host = host, title = "저녁", startsAt = startsAt, status = status))
        participants.saveAndFlush(Participant(saved, host))
        return saved
    }

    private val json =
        """{"name":"스시집","category":"음식점 > 일식","address":"서울 은평구 수색로 256","lat":37.5808,"lng":126.8956,""" +
            """"placeUrl":"http://place.map.kakao.com/123"}"""

    private fun confirm(
        user: User,
        appointment: Appointment,
        body: String = json,
    ): ResultActions =
        mockMvc.perform(
            put("/api/v1/appointments/${appointment.id}/restaurant")
                .header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body),
        )

    private fun clear(
        user: User,
        appointment: Appointment,
    ): ResultActions =
        mockMvc.perform(delete("/api/v1/appointments/${appointment.id}/restaurant").header(HttpHeaders.AUTHORIZATION, bearer(user)))

    @Test
    fun `주선자가 추천에 없는 식당도 약속 식당으로 정하면 상세에 나온다`() {
        val host = user("주선자")
        val a = appointment(host)

        confirm(host, a)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.confirmedRestaurant.name").value("스시집"))
            .andExpect(jsonPath("$.confirmedRestaurant.category").value("음식점 > 일식"))
            .andExpect(jsonPath("$.confirmedRestaurant.address").value("서울 은평구 수색로 256"))
            .andExpect(jsonPath("$.confirmedRestaurant.lat").value(37.5808))
            .andExpect(jsonPath("$.confirmedRestaurant.placeUrl").value("http://place.map.kakao.com/123"))
    }

    @Test
    fun `정하기 전에는 confirmedRestaurant가 없다`() {
        val host = user("주선자")
        val a = appointment(host)

        mockMvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/appointments/${a.id}")
                .header(HttpHeaders.AUTHORIZATION, bearer(host)),
        ).andExpect(jsonPath("$.confirmedRestaurant").doesNotExist())
    }

    @Test
    fun `카테고리와 주소와 링크가 없어도 정할 수 있다`() {
        val host = user("주선자")
        val a = appointment(host)

        confirm(host, a, """{"name":"이름만","lat":37.5,"lng":127.0}""")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.confirmedRestaurant.name").value("이름만"))
            .andExpect(jsonPath("$.confirmedRestaurant.category").value(""))
    }

    @Test
    fun `다시 정하면 바뀌고 해제하면 사라진다`() {
        val host = user("주선자")
        val a = appointment(host)
        confirm(host, a)

        confirm(host, a, """{"name":"국밥집","lat":37.5,"lng":127.0}""").andExpect(jsonPath("$.confirmedRestaurant.name").value("국밥집"))
        clear(host, a).andExpect(status().isOk).andExpect(jsonPath("$.confirmedRestaurant").doesNotExist())
        clear(host, a).andExpect(status().isOk)
    }

    @Test
    fun `주선자가 아니면 403이다`() {
        val host = user("주선자")
        val guest = user("손님")
        val a = appointment(host)
        participants.saveAndFlush(Participant(a, guest))

        confirm(guest, a).andExpect(status().isForbidden)
        clear(guest, a).andExpect(status().isForbidden)
    }

    @Test
    fun `이름이 비었거나 좌표가 범위를 벗어나면 400이다`() {
        val host = user("주선자")
        val a = appointment(host)

        confirm(host, a, """{"name":"  ","lat":37.5,"lng":127.0}""").andExpect(status().isBadRequest)
        confirm(host, a, """{"name":"가게","lat":91.0,"lng":127.0}""").andExpect(status().isBadRequest)
        confirm(host, a, """{"name":"가게"}""").andExpect(status().isBadRequest)
    }

    @Test
    fun `취소됐거나 지난 약속이면 409이다`() {
        val host = user("주선자")
        val canceled = appointment(host, AppointmentStatus.CANCELED)
        val past = appointment(host, startsAt = Instant.now().minus(1, ChronoUnit.DAYS))

        confirm(host, canceled).andExpect(status().isConflict).andExpect(jsonPath("$.code").value("APPOINTMENT_CANCELED"))
        confirm(host, past).andExpect(status().isConflict).andExpect(jsonPath("$.code").value("APPOINTMENT_NOT_UPCOMING"))
    }

    @Test
    fun `추천을 다시 계산해도 정한 식당은 남는다`() {
        val host = user("주선자")
        val a = appointment(host)
        confirm(host, a)

        mockMvc.perform(
            put("/api/v1/appointments/${a.id}/recommendations")
                .header(HttpHeaders.AUTHORIZATION, bearer(host))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"items":[]}"""),
        )

        mockMvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/appointments/${a.id}")
                .header(HttpHeaders.AUTHORIZATION, bearer(host)),
        ).andExpect(jsonPath("$.confirmedRestaurant.name").value("스시집"))
    }
}
