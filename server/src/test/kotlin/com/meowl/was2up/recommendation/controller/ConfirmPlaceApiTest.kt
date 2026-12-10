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

/** 약속 장소(역) 정하기와 식당 위치 저장. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig::class)
@Transactional
class ConfirmPlaceApiTest {
    @Autowired lateinit var mockMvc: MockMvc

    @Autowired lateinit var users: UserRepository

    @Autowired lateinit var appointments: AppointmentRepository

    @Autowired lateinit var participants: ParticipantRepository

    @Autowired lateinit var tokenProvider: JwtTokenProvider

    private var nextKakaoId = 80000L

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

    private fun item(
        rank: Int,
        station: String,
    ) = """{"rank":$rank,"stationName":"$station","stationLat":37.5,"stationLng":127.0,"maxDistanceM":1000.0,""" +
        """"gapM":100.0,"matchedCount":3,"score":0.8,"restaurants":[{"name":"스시집","category":"일식","address":"서울 강남구 1","lat":37.501,"lng":127.002,"placeUrl":"http://place.map.kakao.com/1"}]}"""

    private fun saveRecommendations(
        user: User,
        appointment: Appointment,
    ): ResultActions =
        mockMvc.perform(
            put("/api/v1/appointments/${appointment.id}/recommendations")
                .header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"items":[${item(1, "사당역")},${item(2, "강남역")}]}"""),
        )

    private fun confirm(
        user: User,
        appointment: Appointment,
        rank: Int,
    ): ResultActions =
        mockMvc.perform(
            put("/api/v1/appointments/${appointment.id}/place")
                .header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"rank":$rank}"""),
        )

    @Test
    fun `식당의 위치 주소 링크가 저장되어 상세로 돌아온다`() {
        val host = user("미미")
        val appointment = appointment(host)

        saveRecommendations(host, appointment)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.recommendations[0].restaurants[0].address").value("서울 강남구 1"))
            .andExpect(jsonPath("$.recommendations[0].restaurants[0].lat").value(37.501))
            .andExpect(jsonPath("$.recommendations[0].restaurants[0].placeUrl").value("http://place.map.kakao.com/1"))
    }

    @Test
    fun `주선자가 정하면 상세에 약속 장소가 나온다`() {
        val host = user("미미")
        val appointment = appointment(host)
        saveRecommendations(host, appointment).andExpect(status().isOk)

        confirm(host, appointment, 2)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.confirmedStation.stationName").value("강남역"))
            .andExpect(jsonPath("$.confirmedStation.lat").value(37.5))
    }

    @Test
    fun `정하기 전에는 confirmedStation이 없다`() {
        val host = user("미미")
        val appointment = appointment(host)
        saveRecommendations(host, appointment).andExpect(status().isOk).andExpect(jsonPath("$.confirmedStation").doesNotExist())
    }

    @Test
    fun `주선자가 아니면 정할 수 없다`() {
        val host = user("미미")
        val guest = user("보미")
        val appointment = appointment(host)
        participants.saveAndFlush(Participant(appointment, guest))
        saveRecommendations(host, appointment).andExpect(status().isOk)

        confirm(guest, appointment, 1).andExpect(status().isForbidden)
    }

    @Test
    fun `없는 순위는 404이다`() {
        val host = user("미미")
        val appointment = appointment(host)
        saveRecommendations(host, appointment).andExpect(status().isOk)

        confirm(host, appointment, 4)
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("RECOMMENDATION_NOT_FOUND"))
    }

    @Test
    fun `취소된 약속과 지난 약속에서는 정할 수 없다`() {
        val host = user("미미")
        val canceled = appointment(host, status = AppointmentStatus.CANCELED)
        confirm(host, canceled, 1).andExpect(status().isConflict).andExpect(jsonPath("$.code").value("APPOINTMENT_CANCELED"))

        val past = appointment(host, startsAt = Instant.now().minus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS))
        confirm(host, past, 1).andExpect(status().isConflict).andExpect(jsonPath("$.code").value("APPOINTMENT_NOT_UPCOMING"))
    }

    @Test
    fun `다시 정하면 바뀌고 해제할 수 있다`() {
        val host = user("미미")
        val appointment = appointment(host)
        saveRecommendations(host, appointment).andExpect(status().isOk)
        confirm(host, appointment, 1).andExpect(status().isOk)

        confirm(host, appointment, 2).andExpect(jsonPath("$.confirmedStation.stationName").value("강남역"))

        mockMvc.perform(delete("/api/v1/appointments/${appointment.id}/place").header(HttpHeaders.AUTHORIZATION, bearer(host)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.confirmedStation").doesNotExist())
    }

    @Test
    fun `추천을 다시 저장하면 정한 약속 장소가 해제된다`() {
        val host = user("미미")
        val appointment = appointment(host)
        saveRecommendations(host, appointment).andExpect(status().isOk)
        confirm(host, appointment, 1).andExpect(status().isOk)

        saveRecommendations(host, appointment).andExpect(jsonPath("$.confirmedStation").doesNotExist())
    }
}
