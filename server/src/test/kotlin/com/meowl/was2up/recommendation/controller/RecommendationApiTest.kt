package com.meowl.was2up.recommendation.controller

import com.meowl.was2up.TestcontainersConfig
import com.meowl.was2up.appointment.entity.Appointment
import com.meowl.was2up.appointment.entity.AppointmentStatus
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
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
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
class RecommendationApiTest {
    @Autowired lateinit var mockMvc: MockMvc

    @Autowired lateinit var users: UserRepository

    @Autowired lateinit var appointments: AppointmentRepository

    @Autowired lateinit var participants: ParticipantRepository

    @Autowired lateinit var recommendations: RecommendationRepository

    @Autowired lateinit var tokenProvider: JwtTokenProvider

    private var nextKakaoId = 50000L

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

    /** 추천 항목 JSON 한 개. 검증을 확인하려고 값을 바꿀 수 있게 했다. */
    private fun item(
        rank: Int = 1,
        station: String = "사당역",
        lat: Double = 37.4765,
        lng: Double = 126.9816,
        maxDistanceM: Double = 4200.0,
        gapM: Double = 800.0,
        matchedCount: Int = 12,
        score: Double = 0.81,
        restaurants: String = """[{"name":"스시집","category":"음식점 > 일식 > 초밥"}]""",
    ) = """{"rank":$rank,"stationName":"$station","stationLat":$lat,"stationLng":$lng,""" +
        """"maxDistanceM":$maxDistanceM,"gapM":$gapM,"matchedCount":$matchedCount,"score":$score,"restaurants":$restaurants}"""

    private fun save(
        user: User,
        appointment: Appointment,
        vararg items: String,
    ): ResultActions = saveRaw(user, appointment.id!!, """{"items":[${items.joinToString(",")}]}""")

    private fun saveRaw(
        user: User,
        appointmentId: Long,
        json: String,
    ): ResultActions =
        mockMvc.perform(
            put("/api/v1/appointments/$appointmentId/recommendations")
                .header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json),
        )

    private fun assertBadRequest(result: ResultActions) {
        result.andExpect(status().isBadRequest).andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    // ----- 저장 -----

    @Test
    fun `참여자가 저장하면 순위 순으로 식당 목록과 함께 상세에 나온다`() {
        val host = user("미미")
        val appointment = appointment(host)

        save(host, appointment, item(rank = 2, station = "이수역", restaurants = "[]"), item(rank = 1))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.recommendations.length()").value(2))
            .andExpect(jsonPath("$.recommendations[0].rank").value(1))
            .andExpect(jsonPath("$.recommendations[0].stationName").value("사당역"))
            .andExpect(jsonPath("$.recommendations[0].maxDistanceM").value(4200.0))
            .andExpect(jsonPath("$.recommendations[0].matchedCount").value(12))
            .andExpect(jsonPath("$.recommendations[0].restaurants[0].name").value("스시집"))
            .andExpect(jsonPath("$.recommendations[0].computedAt").exists())
            .andExpect(jsonPath("$.recommendations[1].stationName").value("이수역"))
            .andExpect(jsonPath("$.recommendations[1].restaurants.length()").value(0))
    }

    @Test
    fun `주선자가 아닌 참여자도 저장할 수 있고 다른 참여자의 상세에서 같은 순위가 보인다`() {
        val host = user("미미")
        val guest = user("보미")
        val appointment = appointment(host)
        participants.saveAndFlush(Participant(appointment, guest))

        save(guest, appointment, item()).andExpect(status().isOk)

        mockMvc.perform(get("/api/v1/appointments/${appointment.id}").header(HttpHeaders.AUTHORIZATION, bearer(host)))
            .andExpect(jsonPath("$.recommendations.length()").value(1))
            .andExpect(jsonPath("$.recommendations[0].stationName").value("사당역"))
    }

    @Test
    fun `다시 저장하면 이전 결과를 덮어쓰고 같은 순위도 다시 쓸 수 있다`() {
        val host = user("미미")
        val appointment = appointment(host)
        save(host, appointment, item(rank = 1), item(rank = 2, station = "이수역"), item(rank = 3, station = "총신대입구역")).andExpect(status().isOk)

        save(host, appointment, item(rank = 1, station = "강남역"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.recommendations.length()").value(1))
            .andExpect(jsonPath("$.recommendations[0].stationName").value("강남역"))

        assertEquals(1, recommendations.findByAppointmentIdOrderByRank(appointment.id!!).size)
    }

    @Test
    fun `한 약속의 결과를 덮어써도 다른 약속의 결과는 그대로이다`() {
        val host = user("미미")
        val mine = appointment(host)
        val other = appointment(host)
        save(host, other, item(station = "다른약속역")).andExpect(status().isOk)

        save(host, mine, item(station = "내약속역")).andExpect(status().isOk)

        assertEquals("다른약속역", recommendations.findByAppointmentIdOrderByRank(other.id!!).single().stationName)
    }

    @Test
    fun `식당 목록을 생략하면 빈 목록으로 저장된다`() {
        val host = user("미미")
        val appointment = appointment(host)
        val noRestaurants =
            """{"rank":1,"stationName":"사당역","stationLat":37.47,"stationLng":126.98,""" +
                """"maxDistanceM":4200,"gapM":800,"matchedCount":0,"score":0.5}"""

        save(host, appointment, noRestaurants)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.recommendations[0].restaurants.length()").value(0))
    }

    // ----- 검증 -----

    @Test
    fun `항목이 비어 있으면 400이다`() {
        val host = user("미미")

        assertBadRequest(save(host, appointment(host)))
    }

    @Test
    fun `items가 없으면 400이다`() {
        val host = user("미미")

        assertBadRequest(saveRaw(host, appointment(host).id!!, "{}"))
    }

    @Test
    fun `항목이 5개를 넘으면 400이다`() {
        val host = user("미미")

        assertBadRequest(save(host, appointment(host), *(1..6).map { item(rank = it) }.toTypedArray()))
    }

    @Test
    fun `순위가 겹치면 400이다`() {
        val host = user("미미")

        assertBadRequest(save(host, appointment(host), item(rank = 1), item(rank = 1, station = "이수역")))
    }

    @Test
    fun `순위가 1부터 이어지지 않으면 400이다`() {
        val host = user("미미")

        assertBadRequest(save(host, appointment(host), item(rank = 1), item(rank = 3, station = "이수역")))
    }

    @Test
    fun `순위가 0이면 400이다`() {
        val host = user("미미")

        assertBadRequest(save(host, appointment(host), item(rank = 0)))
    }

    @Test
    fun `역 이름이 공백이면 400이다`() {
        val host = user("미미")

        assertBadRequest(save(host, appointment(host), item(station = "   ")))
    }

    @Test
    fun `위도가 범위를 벗어나면 400이다`() {
        val host = user("미미")

        assertBadRequest(save(host, appointment(host), item(lat = 91.0)))
    }

    @Test
    fun `거리가 음수이면 400이다`() {
        val host = user("미미")

        assertBadRequest(save(host, appointment(host), item(maxDistanceM = -1.0)))
    }

    @Test
    fun `점수가 0에서 1 사이가 아니면 400이다`() {
        val host = user("미미")

        assertBadRequest(save(host, appointment(host), item(score = 1.5)))
    }

    @Test
    fun `식당이 30개를 넘으면 400이다`() {
        val host = user("미미")
        val tooMany = (1..31).joinToString(",", "[", "]") { """{"name":"식당$it","category":"음식점"}""" }

        assertBadRequest(save(host, appointment(host), item(restaurants = tooMany)))
    }

    @Test
    fun `식당 이름이 비어 있으면 400이다`() {
        val host = user("미미")

        assertBadRequest(save(host, appointment(host), item(restaurants = """[{"name":" ","category":"음식점"}]""")))
    }

    // ----- 권한과 상태 -----

    @Test
    fun `참여자가 아닌 사람이 저장하면 403이고 아무것도 저장되지 않는다`() {
        val host = user("미미")
        val appointment = appointment(host)

        save(user("낯선이"), appointment, item())
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))

        assertEquals(0, recommendations.findByAppointmentIdOrderByRank(appointment.id!!).size)
    }

    @Test
    fun `없는 약속에 저장하면 404 APPOINTMENT_NOT_FOUND이다`() {
        saveRaw(user("미미"), 987654321L, """{"items":[${item()}]}""")
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("APPOINTMENT_NOT_FOUND"))
    }

    @Test
    fun `취소된 약속에는 저장할 수 없다`() {
        val host = user("미미")

        save(host, appointment(host, AppointmentStatus.CANCELED), item())
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("APPOINTMENT_CANCELED"))
    }

    @Test
    fun `로그인하지 않고 저장하면 401이다`() {
        mockMvc.perform(put("/api/v1/appointments/1/recommendations").contentType(MediaType.APPLICATION_JSON).content("""{"items":[${item()}]}"""))
            .andExpect(status().isUnauthorized)
    }
}
