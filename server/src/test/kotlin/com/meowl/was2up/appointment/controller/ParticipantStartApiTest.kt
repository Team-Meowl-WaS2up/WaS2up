package com.meowl.was2up.appointment.controller

import com.meowl.was2up.TestcontainersConfig
import com.meowl.was2up.appointment.entity.Appointment
import com.meowl.was2up.appointment.entity.AppointmentStatus
import com.meowl.was2up.appointment.entity.Participant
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
class ParticipantStartApiTest {
    @Autowired lateinit var mockMvc: MockMvc

    @Autowired lateinit var users: UserRepository

    @Autowired lateinit var appointments: AppointmentRepository

    @Autowired lateinit var participants: ParticipantRepository

    @Autowired lateinit var keywordRepository: ParticipantKeywordRepository

    @Autowired lateinit var tokenProvider: JwtTokenProvider

    private var nextKakaoId = 70000L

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

    private fun update(
        user: User,
        appointmentId: Long,
        json: String,
    ): ResultActions =
        mockMvc.perform(
            put("/api/v1/appointments/$appointmentId/participants/me")
                .header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json),
        )

    private fun body(
        keywords: String = "[]",
        extra: String = "",
    ) = """{$extra"keywords":$keywords}"""

    private fun start(
        lat: String = "37.5",
        lng: String = "127.0",
        label: String = "회사",
        address: String = "서울시 강남구",
    ) = """"startLabel":"$label","startAddress":"$address","startLat":$lat,"startLng":$lng,"""

    private fun keywordsOf(
        appointment: Appointment,
        user: User,
    ): Set<String> {
        val participant = participants.findByAppointmentIdAndUserId(appointment.id!!, user.id!!)!!
        return keywordRepository.findByParticipantId(participant.id!!).map { it.keyword }.toSet()
    }

    private fun assertBadRequest(result: ResultActions) {
        result.andExpect(status().isBadRequest).andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    // ----- 출발지를 비운 참여자의 집 좌표 대체 -----

    private fun userWithHome(nickname: String, lat: Double, lng: Double) =
        users.saveAndFlush(
            User(kakaoId = nextKakaoId++, nickname = nickname, homeAddress = "서울 마포구 양화로 160", homeLat = lat, homeLng = lng),
        )

    private fun detailAs(
        viewer: User,
        appointment: Appointment,
    ): ResultActions =
        mockMvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/v1/appointments/${appointment.id}")
                .header(HttpHeaders.AUTHORIZATION, bearer(viewer)),
        )

    @Test
    fun `출발지를 비운 참여자는 집 좌표를 약 1km로 뭉뚱그려 채우고 주소는 주지 않는다`() {
        val host = user("미미")
        val guest = userWithHome("보미", lat = 37.55724, lng = 126.92456)
        val appointment = appointment(host)
        participants.saveAndFlush(Participant(appointment, guest))

        detailAs(host, appointment)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.participants[1].start.lat").value(37.56))
            .andExpect(jsonPath("$.participants[1].start.lng").value(126.92))
            .andExpect(jsonPath("$.participants[1].start.fromHome").value(true))
            .andExpect(jsonPath("$.participants[1].start.address").doesNotExist())
            .andExpect(jsonPath("$.participants[1].start.label").doesNotExist())
    }

    @Test
    fun `직접 입력한 출발지는 정확한 값 그대로이고 fromHome이 아니다`() {
        val host = userWithHome("미미", lat = 37.1, lng = 127.1)
        val appointment = appointment(host)
        update(host, appointment.id!!, body("[]", start(lat = "37.50861", lng = "126.95712", label = "흑석동"))).andExpect(status().isOk)

        detailAs(host, appointment)
            .andExpect(jsonPath("$.participants[0].start.lat").value(37.50861))
            .andExpect(jsonPath("$.participants[0].start.lng").value(126.95712))
            .andExpect(jsonPath("$.participants[0].start.label").value("흑석동"))
            .andExpect(jsonPath("$.participants[0].start.fromHome").value(false))
    }

    @Test
    fun `출발지도 집도 없으면 start는 없다`() {
        val host = user("미미")
        val appointment = appointment(host)

        detailAs(host, appointment).andExpect(jsonPath("$.participants[0].start").doesNotExist())
    }

    @Test
    fun `출발지를 비우면 집 좌표로 돌아가고 다른 참여자에게도 뭉뚱그린 값만 보인다`() {
        val host = userWithHome("미미", lat = 37.4979, lng = 127.0276)
        val guest = user("보미")
        val appointment = appointment(host)
        participants.saveAndFlush(Participant(appointment, guest))
        update(host, appointment.id!!, body("[]", start())).andExpect(status().isOk)
        update(host, appointment.id!!, body("[]")).andExpect(status().isOk)

        detailAs(guest, appointment)
            .andExpect(jsonPath("$.participants[0].start.lat").value(37.5))
            .andExpect(jsonPath("$.participants[0].start.lng").value(127.03))
            .andExpect(jsonPath("$.participants[0].start.fromHome").value(true))
    }

    // ----- 저장 -----

    @Test
    fun `출발지와 키워드를 저장하면 상세에 반영된다`() {
        val host = user("미미")
        val appointment = appointment(host)

        update(host, appointment.id!!, body("""["초밥","라멘"]""", start()))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.participants[0].start.label").value("회사"))
            .andExpect(jsonPath("$.participants[0].start.address").value("서울시 강남구"))
            .andExpect(jsonPath("$.participants[0].start.lat").value(37.5))
            .andExpect(jsonPath("$.participants[0].start.lng").value(127.0))
            .andExpect(jsonPath("$.keywords.length()").value(2))

        assertEquals(setOf("초밥", "라멘"), keywordsOf(appointment, host))
    }

    @Test
    fun `내 것만 바뀌고 다른 참여자의 출발지와 키워드는 그대로이다`() {
        val host = user("미미")
        val guest = user("보미")
        val appointment = appointment(host)
        participants.saveAndFlush(Participant(appointment, guest))
        update(guest, appointment.id!!, body("""["파스타"]""", start(label = "학교"))).andExpect(status().isOk)

        update(host, appointment.id!!, body("""["초밥"]""", start(lat = "36.0", lng = "128.0"))).andExpect(status().isOk)

        assertEquals(setOf("파스타"), keywordsOf(appointment, guest))
        assertEquals(setOf("초밥"), keywordsOf(appointment, host))
        assertEquals("학교", participants.findByAppointmentIdAndUserId(appointment.id!!, guest.id!!)!!.startLabel)
    }

    @Test
    fun `키워드는 통째로 교체되어 유지 삭제 추가가 반영되고 같은 값을 다시 보내도 된다`() {
        val host = user("미미")
        val appointment = appointment(host)
        update(host, appointment.id!!, body("""["초밥","라멘","파스타"]""")).andExpect(status().isOk)

        update(host, appointment.id!!, body("""["라멘","피자"]""")).andExpect(status().isOk)
        assertEquals(setOf("라멘", "피자"), keywordsOf(appointment, host))

        update(host, appointment.id!!, body("""["라멘","피자"]""")).andExpect(status().isOk)
        assertEquals(setOf("라멘", "피자"), keywordsOf(appointment, host))
    }

    @Test
    fun `빈 목록을 보내면 키워드가 모두 지워진다`() {
        val host = user("미미")
        val appointment = appointment(host)
        update(host, appointment.id!!, body("""["초밥"]""")).andExpect(status().isOk)

        update(host, appointment.id!!, body("[]"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.keywords.length()").value(0))

        assertEquals(emptySet(), keywordsOf(appointment, host))
    }

    @Test
    fun `좌표를 null로 보내면 출발지가 초기화된다`() {
        val host = user("미미")
        val appointment = appointment(host)
        update(host, appointment.id!!, body("[]", start())).andExpect(status().isOk)

        update(host, appointment.id!!, body("[]"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.participants[0].start").doesNotExist())
    }

    @Test
    fun `키워드의 앞뒤 공백 빈 값 중복은 정리된다`() {
        val host = user("미미")
        val appointment = appointment(host)

        update(host, appointment.id!!, body("""["  초밥 ","초밥","","   ","라멘"]""")).andExpect(status().isOk)

        assertEquals(setOf("초밥", "라멘"), keywordsOf(appointment, host))
    }

    @Test
    fun `이미 지난 약속에서도 바꿀 수 있다`() {
        val host = user("미미")
        val appointment = appointment(host, startsAt = Instant.now().minus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS))

        update(host, appointment.id!!, body("""["초밥"]""")).andExpect(status().isOk)
    }

    // ----- 검증 -----

    @Test
    fun `키워드가 5개를 넘으면 400이다`() {
        val host = user("미미")

        assertBadRequest(update(host, appointment(host).id!!, body("""["a","b","c","d","e","f"]""")))
    }

    @Test
    fun `정리한 뒤 5개이면 통과한다`() {
        val host = user("미미")
        val appointment = appointment(host)

        update(host, appointment.id!!, body("""["a","b","c","d","e","e"," "]""")).andExpect(status().isOk)

        assertEquals(5, keywordsOf(appointment, host).size)
    }

    @Test
    fun `키워드가 50자를 넘으면 400이다`() {
        val host = user("미미")
        val long = "가".repeat(51)

        assertBadRequest(update(host, appointment(host).id!!, body("""["$long"]""")))
    }

    @Test
    fun `위도만 보내면 400이다`() {
        val host = user("미미")

        assertBadRequest(update(host, appointment(host).id!!, body("[]", """"startLat":37.5,""")))
    }

    @Test
    fun `좌표 없이 주소만 보내면 400이다`() {
        val host = user("미미")

        assertBadRequest(update(host, appointment(host).id!!, body("[]", """"startAddress":"서울시",""")))
    }

    @Test
    fun `위도가 범위를 벗어나면 400이다`() {
        val host = user("미미")

        assertBadRequest(update(host, appointment(host).id!!, body("[]", start(lat = "91.0"))))
    }

    @Test
    fun `keywords가 없으면 400이다`() {
        val host = user("미미")

        assertBadRequest(update(host, appointment(host).id!!, """{"startLat":37.5,"startLng":127.0}"""))
    }

    // ----- 권한과 상태 -----

    @Test
    fun `취소된 약속에서는 바꿀 수 없다`() {
        val host = user("미미")

        update(host, appointment(host, AppointmentStatus.CANCELED).id!!, body("""["초밥"]"""))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("APPOINTMENT_CANCELED"))
    }

    @Test
    fun `참여자가 아니면 403이다`() {
        val host = user("미미")
        val appointment = appointment(host)

        update(user("낯선이"), appointment.id!!, body("""["초밥"]"""))
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))

        assertEquals(emptySet(), keywordsOf(appointment, host))
    }

    @Test
    fun `없는 약속이면 404 APPOINTMENT_NOT_FOUND이다`() {
        update(user("미미"), 987654321L, body())
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("APPOINTMENT_NOT_FOUND"))
    }

    @Test
    fun `로그인하지 않으면 401이다`() {
        mockMvc.perform(put("/api/v1/appointments/1/participants/me").contentType(MediaType.APPLICATION_JSON).content(body()))
            .andExpect(status().isUnauthorized)
    }
}
