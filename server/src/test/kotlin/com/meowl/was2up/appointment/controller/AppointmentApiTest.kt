package com.meowl.was2up.appointment.controller

import com.jayway.jsonpath.JsonPath
import com.meowl.was2up.TestcontainersConfig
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
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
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
class AppointmentApiTest {
    @Autowired lateinit var mockMvc: MockMvc

    @Autowired lateinit var users: UserRepository

    @Autowired lateinit var appointments: AppointmentRepository

    @Autowired lateinit var participants: ParticipantRepository

    @Autowired lateinit var keywords: ParticipantKeywordRepository

    @Autowired lateinit var recommendations: RecommendationRepository

    @Autowired lateinit var tokenProvider: JwtTokenProvider

    private var nextKakaoId = 9000L

    private fun user(nickname: String) = users.saveAndFlush(User(kakaoId = nextKakaoId++, nickname = nickname))

    private fun bearer(user: User) = "Bearer ${tokenProvider.issue(requireNotNull(user.id))}"

    private fun inDays(days: Long): Instant = Instant.now().plus(days, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS)

    /** API가 과거 시각을 막으므로, 지난 약속은 DB에 직접 넣는다. */
    private fun appointment(
        host: User,
        title: String,
        startsAt: Instant,
        status: AppointmentStatus = AppointmentStatus.ACTIVE,
    ): Appointment {
        val saved = appointments.saveAndFlush(Appointment(host = host, title = title, startsAt = startsAt, status = status))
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

    private fun createRequest(json: String): ResultActions = createRequest(json, bearer(user("작성자${nextKakaoId}")))

    private fun createRequest(
        json: String,
        authorization: String,
    ): ResultActions =
        mockMvc.perform(
            post("/api/v1/appointments")
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json),
        )

    private fun list(
        user: User,
        filter: String? = null,
    ): ResultActions =
        mockMvc.perform(
            get("/api/v1/appointments" + (filter?.let { "?filter=$it" } ?: "")).header(HttpHeaders.AUTHORIZATION, bearer(user)),
        )

    private fun detail(
        user: User,
        id: Long,
    ): ResultActions = mockMvc.perform(get("/api/v1/appointments/$id").header(HttpHeaders.AUTHORIZATION, bearer(user)))

    // ----- 생성 -----

    @Test
    fun `약속을 만들면 201이고 만든 사람이 주선자이자 첫 참여자이다`() {
        val host = user("미미")
        val startsAt = inDays(7)

        val body =
            createRequest("""{"title":"  주말 저녁  ","startsAt":"$startsAt"}""", bearer(host))
                .andExpect(status().isCreated)
                .andExpect(jsonPath("$.title").value("주말 저녁"))
                .andExpect(jsonPath("$.startsAt").value(startsAt.toString()))
                .andExpect(jsonPath("$.status").value("UPCOMING"))
                .andExpect(jsonPath("$.hostId").value(host.id))
                .andExpect(jsonPath("$.participants.length()").value(1))
                .andExpect(jsonPath("$.participants[0].userId").value(host.id))
                .andExpect(jsonPath("$.participants[0].isHost").value(true))
                .andExpect(jsonPath("$.participants[0].nickname").value("미미"))
                .andExpect(jsonPath("$.recommendations.length()").value(0))
                .andReturn().response.contentAsString

        val id = JsonPath.read<Int>(body, "$.id").toLong()
        assertEquals(listOf(host.id), participants.findByAppointmentId(id).map { it.user.id })
    }

    @Test
    fun `제목이 비어 있으면 400 INVALID_REQUEST이다`() {
        createRequest("""{"title":"   ","startsAt":"${inDays(7)}"}""")
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    @Test
    fun `제목이 100자를 넘으면 400 INVALID_REQUEST이다`() {
        createRequest("""{"title":"${"가".repeat(101)}","startsAt":"${inDays(7)}"}""")
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    @Test
    fun `시각이 없으면 400 INVALID_REQUEST이다`() {
        createRequest("""{"title":"저녁"}""")
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    @Test
    fun `이미 지난 시각으로는 만들 수 없다`() {
        createRequest("""{"title":"저녁","startsAt":"${inDays(-1)}"}""")
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    @Test
    fun `로그인하지 않고 만들면 401이다`() {
        mockMvc.perform(
            post("/api/v1/appointments").contentType(MediaType.APPLICATION_JSON).content("""{"title":"저녁","startsAt":"${inDays(7)}"}"""),
        ).andExpect(status().isUnauthorized)
    }

    // ----- 목록 -----

    @Test
    fun `filter를 생략하면 upcoming이고 가까운 순으로 정렬된다`() {
        val me = user("미미")
        appointment(me, "먼 약속", inDays(10))
        appointment(me, "가까운 약속", inDays(2))
        appointment(me, "지난 약속", inDays(-3))

        list(me)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].title").value("가까운 약속"))
            .andExpect(jsonPath("$[1].title").value("먼 약속"))
            .andExpect(jsonPath("$[0].status").value("UPCOMING"))
    }

    @Test
    fun `past는 지난 약속과 취소된 약속을 최근 순으로 보여 준다`() {
        val me = user("미미")
        appointment(me, "오래전", inDays(-10))
        appointment(me, "어제", inDays(-1))
        appointment(me, "취소됨", inDays(5), AppointmentStatus.CANCELED)
        appointment(me, "다가오는 약속", inDays(3))

        list(me, "past")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(3))
            .andExpect(jsonPath("$[0].title").value("취소됨"))
            .andExpect(jsonPath("$[0].status").value("CANCELED"))
            .andExpect(jsonPath("$[1].title").value("어제"))
            .andExpect(jsonPath("$[1].status").value("PAST"))
            .andExpect(jsonPath("$[2].title").value("오래전"))
    }

    @Test
    fun `취소된 약속은 upcoming에 나오지 않는다`() {
        val me = user("미미")
        appointment(me, "취소됨", inDays(5), AppointmentStatus.CANCELED)

        list(me, "upcoming").andExpect(status().isOk).andExpect(jsonPath("$.length()").value(0))
    }

    @Test
    fun `내가 참여하지 않은 약속은 목록에 나오지 않는다`() {
        val me = user("미미")
        val other = user("보미")
        appointment(other, "남의 약속", inDays(3))
        appointment(me, "내 약속", inDays(3))

        list(me)
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].title").value("내 약속"))
    }

    @Test
    fun `초대받아 참여한 약속도 목록에 나온다`() {
        val host = user("미미")
        val guest = user("보미")
        join(appointment(host, "같이 먹자", inDays(3)), guest)

        list(guest)
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].title").value("같이 먹자"))
            .andExpect(jsonPath("$[0].hostNickname").value("미미"))
    }

    @Test
    fun `카드에는 키워드 합집합과 참여 인원이 나온다`() {
        val host = user("미미")
        val guest = user("보미")
        val appointment = appointment(host, "저녁", inDays(3))
        keywords.saveAndFlush(ParticipantKeyword(participants.findByAppointmentIdAndUserId(appointment.id!!, host.id!!)!!, "초밥"))
        join(appointment, guest, "초밥", "고기")

        list(host)
            .andExpect(jsonPath("$[0].invitedCount").value(2))
            .andExpect(jsonPath("$[0].keywords.length()").value(2))
            .andExpect(jsonPath("$[0].keywords[0]").value("고기"))
            .andExpect(jsonPath("$[0].keywords[1]").value("초밥"))
    }

    @Test
    fun `키워드가 없는 약속은 빈 키워드 목록이다`() {
        val me = user("미미")
        appointment(me, "저녁", inDays(3))

        list(me).andExpect(jsonPath("$[0].keywords.length()").value(0))
    }

    @Test
    fun `filter 값이 upcoming이나 past가 아니면 400이다`() {
        list(user("미미"), "all")
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    @Test
    fun `filter는 대소문자를 구분하지 않는다`() {
        val me = user("미미")
        appointment(me, "지난 약속", inDays(-3))

        list(me, "PAST").andExpect(status().isOk).andExpect(jsonPath("$.length()").value(1))
    }

    @Test
    fun `로그인하지 않고 목록을 부르면 401이다`() {
        mockMvc.perform(get("/api/v1/appointments")).andExpect(status().isUnauthorized)
    }

    // ----- 상세 -----

    @Test
    fun `참여자는 참여자별 출발지와 키워드가 들어 있는 상세를 본다`() {
        val host = user("미미")
        val guest = user("보미")
        val appointment = appointment(host, "저녁", inDays(3))
        participants.findByAppointmentIdAndUserId(appointment.id!!, host.id!!)!!.apply {
            startLabel = "흑석동"
            startAddress = "서울 동작구 흑석동"
            startLat = 37.5086
            startLng = 126.9637
            participants.saveAndFlush(this)
        }
        join(appointment, guest, "고기")

        detail(guest, appointment.id!!)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.title").value("저녁"))
            .andExpect(jsonPath("$.participants.length()").value(2))
            .andExpect(jsonPath("$.participants[0].isHost").value(true))
            .andExpect(jsonPath("$.participants[0].start.label").value("흑석동"))
            .andExpect(jsonPath("$.participants[0].start.lat").value(37.5086))
            .andExpect(jsonPath("$.participants[1].isHost").value(false))
            .andExpect(jsonPath("$.participants[1].start").doesNotExist())
            .andExpect(jsonPath("$.participants[1].keywords[0]").value("고기"))
            .andExpect(jsonPath("$.keywords[0]").value("고기"))
    }

    @Test
    fun `추천 결과는 순위 순으로 식당 목록과 함께 나온다`() {
        val host = user("미미")
        val appointment = appointment(host, "저녁", inDays(3))
        listOf(2 to "이수역", 1 to "사당역").forEach { (rank, station) ->
            recommendations.saveAndFlush(
                Recommendation(
                    appointment = appointment,
                    rank = rank,
                    stationName = station,
                    stationLat = 37.47,
                    stationLng = 126.98,
                    maxDistanceM = 4200.0,
                    gapM = 800.0,
                    matchedCount = 12,
                    score = 0.8,
                    restaurantsJson = """[{"name":"스시집","category":"음식점 > 일식 > 초밥"}]""",
                ),
            )
        }

        detail(host, appointment.id!!)
            .andExpect(jsonPath("$.recommendations.length()").value(2))
            .andExpect(jsonPath("$.recommendations[0].rank").value(1))
            .andExpect(jsonPath("$.recommendations[0].stationName").value("사당역"))
            .andExpect(jsonPath("$.recommendations[0].restaurants[0].name").value("스시집"))
            .andExpect(jsonPath("$.recommendations[1].stationName").value("이수역"))
    }

    @Test
    fun `참여자가 아닌 사람이 상세를 부르면 403 FORBIDDEN이다`() {
        val host = user("미미")
        val stranger = user("낯선이")
        val appointment = appointment(host, "저녁", inDays(3))

        detail(stranger, appointment.id!!)
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))
    }

    @Test
    fun `없는 약속이면 404 APPOINTMENT_NOT_FOUND이다`() {
        detail(user("미미"), 987654321L)
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("APPOINTMENT_NOT_FOUND"))
    }

    @Test
    fun `취소된 약속도 참여자는 상세를 볼 수 있고 CANCELED로 보인다`() {
        val host = user("미미")
        val appointment = appointment(host, "저녁", inDays(3), AppointmentStatus.CANCELED)

        detail(host, appointment.id!!)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("CANCELED"))
    }

    @Test
    fun `로그인하지 않고 상세를 부르면 401이다`() {
        mockMvc.perform(get("/api/v1/appointments/1")).andExpect(status().isUnauthorized)
    }
}
