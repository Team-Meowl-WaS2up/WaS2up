package com.meowl.was2up

import com.meowl.was2up.appointment.entity.Appointment
import com.meowl.was2up.appointment.entity.AppointmentStatus
import com.meowl.was2up.appointment.entity.Participant
import com.meowl.was2up.appointment.entity.ParticipantKeyword
import com.meowl.was2up.appointment.repository.AppointmentRepository
import com.meowl.was2up.appointment.repository.ParticipantKeywordRepository
import com.meowl.was2up.appointment.repository.ParticipantRepository
import com.meowl.was2up.recommendation.entity.Recommendation
import com.meowl.was2up.recommendation.repository.RecommendationRepository
import com.meowl.was2up.user.entity.User
import com.meowl.was2up.user.repository.UserRepository
import jakarta.persistence.EntityManager
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Flyway 마이그레이션(V1)과 엔티티가 맞는지, 제약과 연쇄 삭제가 SRS 7.1대로 동작하는지 확인한다.
 * 엔티티와 스키마가 다르면 `ddl-auto: validate` 때문에 컨텍스트가 뜨지 않아 모든 테스트가 실패한다.
 * 각 테스트는 끝나면 롤백된다.
 */
@SpringBootTest
@Import(TestcontainersConfig::class)
@Transactional
class PersistenceTest {
    @Autowired lateinit var users: UserRepository

    @Autowired lateinit var appointments: AppointmentRepository

    @Autowired lateinit var participants: ParticipantRepository

    @Autowired lateinit var keywords: ParticipantKeywordRepository

    @Autowired lateinit var recommendations: RecommendationRepository

    @Autowired lateinit var em: EntityManager

    private var nextKakaoId = 1000L

    private fun user(nickname: String? = null) = users.saveAndFlush(User(kakaoId = nextKakaoId++, nickname = nickname))

    private fun appointment(host: User) =
        appointments.saveAndFlush(Appointment(host = host, title = "주말 저녁", startsAt = Instant.parse("2026-12-20T09:30:00Z")))

    private fun recommendation(
        appointment: Appointment,
        rank: Int,
        restaurantsJson: String = "[]",
    ) = Recommendation(
        appointment = appointment,
        rank = rank,
        stationName = "사당역",
        stationLat = 37.4765,
        stationLng = 126.9816,
        maxDistanceM = 4200.0,
        gapM = 800.0,
        matchedCount = 12,
        score = 0.81,
        restaurantsJson = restaurantsJson,
    )

    private fun flushAndClear() {
        em.flush()
        em.clear()
    }

    @Test
    fun `프로필 입력 전 사용자는 닉네임과 집 주소 없이 저장된다`() {
        val saved = user()
        flushAndClear()

        val found = assertNotNull(users.findByKakaoId(saved.kakaoId))
        assertNull(found.nickname)
        assertNull(found.homeLat)
        assertNotNull(found.createdAt)
    }

    @Test
    fun `닉네임이 비어 있는 사용자는 여러 명이어도 된다`() {
        user()
        user()
        flushAndClear()
    }

    @Test
    fun `같은 카카오 계정은 두 번 저장할 수 없다`() {
        val first = user()

        assertThrows<DataIntegrityViolationException> {
            users.saveAndFlush(User(kakaoId = first.kakaoId))
        }
    }

    @Test
    fun `닉네임은 같아도 되지만 이메일은 대소문자 무시하고 두 번 쓸 수 없다`() {
        val a = user("미미")
        a.email = "mimi@example.com"
        users.saveAndFlush(a)
        user("미미")

        val b = user("보미")
        b.email = "MIMI@example.com"
        assertThrows<DataIntegrityViolationException> { users.saveAndFlush(b) }
    }

    @Test
    fun `약속을 저장하면 기본 상태는 ACTIVE이고 시각이 그대로 돌아온다`() {
        val saved = appointment(user("미미"))
        flushAndClear()

        val found = appointments.findById(saved.id!!).get()
        assertEquals(AppointmentStatus.ACTIVE, found.status)
        assertEquals(Instant.parse("2026-12-20T09:30:00Z"), found.startsAt)
    }

    @Test
    fun `약속 상태가 허용 값이 아니면 DB가 거부한다`() {
        val saved = appointment(user("미미"))
        flushAndClear()

        assertThrows<Exception> {
            em.createNativeQuery("UPDATE appointments SET status = 'DELETED' WHERE id = ?1")
                .setParameter(1, saved.id)
                .executeUpdate()
        }
    }

    @Test
    fun `같은 사용자가 한 약속에 두 번 참여할 수 없다`() {
        val host = user("미미")
        val appointment = appointment(host)
        participants.saveAndFlush(Participant(appointment, host))

        assertThrows<DataIntegrityViolationException> {
            participants.saveAndFlush(Participant(appointment, host))
        }
    }

    @Test
    fun `참여자의 출발지와 키워드를 저장하고 다시 읽는다`() {
        val host = user("미미")
        val participant =
            participants.saveAndFlush(
                Participant(
                    appointment = appointment(host),
                    user = host,
                    startLabel = "흑석동",
                    startAddress = "서울 동작구 흑석동",
                    startLat = 37.5086,
                    startLng = 126.9637,
                ),
            )
        keywords.saveAndFlush(ParticipantKeyword(participant, "초밥"))
        keywords.saveAndFlush(ParticipantKeyword(participant, "파스타"))
        flushAndClear()

        val found = assertNotNull(participants.findByAppointmentIdAndUserId(participant.appointment.id!!, host.id!!))
        assertEquals(37.5086, found.startLat)
        assertEquals(setOf("초밥", "파스타"), keywords.findByParticipantId(found.id!!).map { it.keyword }.toSet())
    }

    @Test
    fun `한 참여자가 같은 키워드를 두 번 넣을 수 없다`() {
        val host = user("미미")
        val participant = participants.saveAndFlush(Participant(appointment(host), host))
        keywords.saveAndFlush(ParticipantKeyword(participant, "초밥"))

        assertThrows<DataIntegrityViolationException> {
            keywords.saveAndFlush(ParticipantKeyword(participant, "초밥"))
        }
    }

    @Test
    fun `추천 결과의 식당 JSON을 저장하고 그대로 읽는다`() {
        val appointment = appointment(user("미미"))
        val json = """[{"name":"스시집","category":"음식점 > 일식 > 초밥"}]"""
        recommendations.saveAndFlush(recommendation(appointment, rank = 1, restaurantsJson = json))
        flushAndClear()

        val found = recommendations.findByAppointmentIdOrderByRank(appointment.id!!).single()
        assertTrue(found.restaurantsJson.contains("스시집"))
        assertEquals("사당역", found.stationName)
    }

    @Test
    fun `한 약속에 같은 순위를 두 번 저장할 수 없다`() {
        val appointment = appointment(user("미미"))
        recommendations.saveAndFlush(recommendation(appointment, rank = 1))

        assertThrows<DataIntegrityViolationException> {
            recommendations.saveAndFlush(recommendation(appointment, rank = 1))
        }
    }

    @Test
    fun `추천을 다시 저장하려고 기존 결과를 지우면 그 약속의 결과만 사라진다`() {
        val host = user("미미")
        val mine = appointment(host)
        val other = appointment(host)
        recommendations.saveAndFlush(recommendation(mine, rank = 1))
        recommendations.saveAndFlush(recommendation(other, rank = 1))

        recommendations.deleteByAppointmentId(mine.id!!)
        flushAndClear()

        assertEquals(0, recommendations.findByAppointmentIdOrderByRank(mine.id!!).size)
        assertEquals(1, recommendations.findByAppointmentIdOrderByRank(other.id!!).size)
    }

    @Test
    fun `사용자를 삭제하면 그 사람의 참여 기록과 키워드가 함께 사라진다`() {
        val host = user("미미")
        val friend = user("보미")
        val appointment = appointment(host)
        participants.saveAndFlush(Participant(appointment, host))
        val friendParticipant = participants.saveAndFlush(Participant(appointment, friend))
        keywords.saveAndFlush(ParticipantKeyword(friendParticipant, "고기"))
        flushAndClear()

        users.deleteById(friend.id!!)
        flushAndClear()

        assertEquals(listOf(host.id), participants.findByAppointmentId(appointment.id!!).map { it.user.id })
        assertEquals(0, keywords.count())
    }

    @Test
    fun `주선자를 삭제하면 약속과 추천 결과도 함께 사라진다`() {
        val host = user("미미")
        val appointment = appointment(host)
        participants.saveAndFlush(Participant(appointment, host))
        recommendations.saveAndFlush(recommendation(appointment, rank = 1))
        flushAndClear()

        users.deleteById(host.id!!)
        flushAndClear()

        assertTrue(appointments.findById(appointment.id!!).isEmpty)
        assertEquals(0, participants.count())
        assertEquals(0, recommendations.count())
    }
}
