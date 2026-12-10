package com.meowl.was2up.appointment.data

import com.meowl.was2up.appointment.domain.AppointmentFilter
import com.meowl.was2up.appointment.domain.AppointmentNotFoundException
import com.meowl.was2up.common.network.AppError
import com.meowl.was2up.common.session.FakeTokenStore
import com.meowl.was2up.user.data.UpdateProfileRequest
import com.meowl.was2up.user.data.UserApi
import com.meowl.was2up.user.data.UserDto
import com.meowl.was2up.user.data.UserRepository
import com.meowl.was2up.user.data.UserSearchDto
import com.meowl.was2up.common.session.SessionManager
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.time.Instant
import java.util.Base64

class RemoteAppointmentRepositoryTest {
    private val at = Instant.parse("2026-12-20T09:00:00Z")

    private fun jwt(sub: Long) =
        "e30." + Base64.getUrlEncoder().withoutPadding().encodeToString("""{"sub":"$sub"}""".toByteArray()) + ".s"

    private fun detail(hostId: Long, vararg recs: Int) = AppointmentDetail(
        id = 1, title = "저녁", startsAt = at, status = AppointmentPhase.UPCOMING, hostId = hostId,
        keywords = listOf("초밥"),
        participants = listOf(
            Participant(1, "은송", isHost = hostId == 1L, start = StartPoint("학교", "주소", 37.5, 127.0), keywords = listOf("초밥")),
            Participant(2, "서영", isHost = hostId == 2L),
        ),
        recommendations = recs.map {
            SavedRecommendation(it, "역$it", 37.5, 127.0, 1000.0, 100.0, 1, 0.5, emptyList(), at)
        },
    )

    private class FakeApi(
        val detail: AppointmentDetail? = null,
        val error: Throwable? = null,
        val summaries: List<AppointmentSummary> = emptyList(),
    ) : AppointmentApi {
        val filters = mutableListOf<String>()

        override suspend fun list(filter: String): List<AppointmentSummary> {
            filters += filter
            error?.let { throw it }
            return summaries
        }

        override suspend fun detail(id: Long): AppointmentDetail = error?.let { throw it } ?: detail!!

        override suspend fun create(request: CreateAppointmentRequest) = TODO()

        override suspend fun update(id: Long, request: UpdateAppointmentRequest) = TODO()

        override suspend fun cancel(id: Long) = TODO()

        override suspend fun delete(id: Long) = TODO()

        override suspend fun join(request: JoinRequest) = TODO()

        override suspend fun invite(id: Long, request: InviteRequest) = TODO()

        override suspend fun confirmPlace(id: Long, request: ConfirmPlaceRequest) = TODO()

        override suspend fun clearPlace(id: Long) = TODO()

        override suspend fun confirmRestaurant(id: Long, request: ConfirmedRestaurant) = TODO()

        override suspend fun clearRestaurant(id: Long) = TODO()

        override suspend fun removeParticipant(id: Long, userId: Long) = TODO()

        override suspend fun updateMine(id: Long, request: UpdateMyParticipationRequest) = TODO()

        override suspend fun saveRecommendations(id: Long, request: SaveRecommendationsRequest) = TODO()
    }

    private class MeApi(val id: Long = 99) : UserApi {
        var calls = 0

        override suspend fun me(): UserDto {
            calls++
            return UserDto(id)
        }

        override suspend fun updateMe(request: UpdateProfileRequest) = TODO()

        override suspend fun deleteMe() = TODO()

        override suspend fun search(nickname: String): List<UserSearchDto> = TODO()
    }

    private fun repo(api: AppointmentApi, token: String?, me: MeApi = MeApi()): RemoteAppointmentRepository {
        val store = FakeTokenStore(token, true)
        return RemoteAppointmentRepository(
            AppointmentRepository(api),
            UserRepository(me, SessionManager(store)),
            store,
        )
    }

    private fun http(status: Int, code: String) = HttpException(
        Response.error<Any>(status, """{"code":"$code","message":"x"}""".toResponseBody("application/json".toMediaType())),
    )

    @Test
    fun `내 id가 주선자 id와 같으면 isHost다`() {
        assertTrue(runBlocking { repo(FakeApi(detail(1)), jwt(1)).getAppointment(1) }.isHost)
        assertFalse(runBlocking { repo(FakeApi(detail(2)), jwt(1)).getAppointment(1) }.isHost)
    }

    @Test
    fun `토큰에서 id를 읽을 수 있으면 내 정보를 따로 부르지 않는다`() {
        val me = MeApi()
        runBlocking { repo(FakeApi(detail(1)), jwt(1), me).getAppointment(1) }
        assertEquals(0, me.calls)
    }

    @Test
    fun `토큰에서 id를 못 읽으면 내 정보로 확인한다`() {
        val me = MeApi(id = 2)
        val result = runBlocking { repo(FakeApi(detail(2)), "opaque", me).getAppointment(1) }
        assertTrue(result.isHost)
        assertEquals(1, me.calls)
    }

    @Test
    fun `추천은 순위 순으로 담긴다`() {
        val result = runBlocking { repo(FakeApi(detail(1, 3, 1, 2)), jwt(1)).getAppointment(1) }
        assertEquals(listOf(1, 2, 3), result.recommendations.map { it.rank })
        assertEquals("학교", result.participants.first().start?.label)
    }

    @Test
    fun `없는 약속이나 참여자가 아닌 약속은 AppointmentNotFoundException이다`() {
        for (e in listOf(http(404, "APPOINTMENT_NOT_FOUND"), http(403, "FORBIDDEN"))) {
            try {
                runBlocking { repo(FakeApi(error = e), jwt(1)).getAppointment(5) }
                fail("예외가 던져져야 한다")
            } catch (expected: AppointmentNotFoundException) {
                // 기대한 동작
            }
        }
    }

    @Test
    fun `네트워크 오류는 AppError로 던진다`() {
        try {
            runBlocking { repo(FakeApi(error = java.io.IOException("offline")), jwt(1)).getAppointment(5) }
            fail("예외가 던져져야 한다")
        } catch (e: AppError) {
            assertEquals(AppError.Kind.NETWORK, e.kind)
        }
    }

    @Test
    fun `목록은 필터에 맞는 서버 요청으로 바뀌고 도메인 모델로 변환된다`() {
        val api = FakeApi(summaries = listOf(AppointmentSummary(3, "회식", at, AppointmentPhase.CANCELED, listOf("고기"), 4, "서영")))
        val repo = repo(api, jwt(1))

        val past = runBlocking { repo.getAppointments(AppointmentFilter.PAST) }
        runBlocking { repo.getAppointments(AppointmentFilter.UPCOMING) }

        assertEquals(listOf("past", "upcoming"), api.filters)
        assertEquals(4, past.single().participantCount)
        assertEquals(com.meowl.was2up.appointment.domain.AppointmentPhase.CANCELED, past.single().phase)
    }
}
