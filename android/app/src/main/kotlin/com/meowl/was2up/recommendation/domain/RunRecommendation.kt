package com.meowl.was2up.recommendation.domain

import com.meowl.was2up.appointment.data.AppointmentDetail
import com.meowl.was2up.appointment.domain.MeetingPlace
import com.meowl.was2up.appointment.data.RecommendationLimits
import com.meowl.was2up.appointment.data.SaveRecommendationItem
import com.meowl.was2up.appointment.data.SaveRecommendationsRequest
import com.meowl.was2up.appointment.data.SavedRestaurant
import com.meowl.was2up.common.network.AppError
import com.meowl.was2up.common.network.toAppError
import com.meowl.was2up.recommendation.KeywordWeight
import com.meowl.was2up.recommendation.LatLng
import com.meowl.was2up.recommendation.RecommendationInput
import com.meowl.was2up.recommendation.RecommendationResult
import com.meowl.was2up.recommendation.RecommendedStation
import com.meowl.was2up.recommendation.Recommender
import javax.inject.Inject
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException

/** 추천 계산에 쓴 한 사람의 출발지. 결과의 참여자별 거리는 이 목록과 같은 순서다. */
data class StartPointUsed(
    val userId: Long,
    val nickname: String?,
    val location: LatLng,
    /** 약속에 출발지를 입력하지 않아 내 집 좌표를 대신 썼다. */
    val fromHome: Boolean,
)

sealed interface RunRecommendationResult {
    /** 계산하고 서버에 저장까지 끝났다. [result]의 `distancesM`은 [starts] 순서다. */
    data class Saved(
        val result: RecommendationResult.Success,
        val starts: List<StartPointUsed>,
        val appointment: AppointmentDetail,
    ) : RunRecommendationResult

    /** 출발지가 정해진 참여자가 2명 미만이다(FR-R-01). [missingNicknames]는 출발지를 아직 모르는 참여자다. */
    data class NotEnoughStartPoints(
        val resolvedCount: Int,
        val missingNicknames: List<String?>,
    ) : RunRecommendationResult

    /** 반경을 10km까지 넓혀도 후보 역이 없다(FR-R-02). */
    data class NoCandidates(val searchedRadiiM: List<Int>) : RunRecommendationResult

    data class Failed(val error: AppError) : RunRecommendationResult
}

/** 추천에 필요한 서버·프로필 정보. 실제 구현은 Retrofit 저장소, 테스트에서는 가짜. 실패는 예외로 던진다. */
interface RecommendationGateway {
    suspend fun appointment(id: Long): AppointmentDetail

    /** 내 사용자 id와 집 좌표(없으면 null). */
    suspend fun me(): MyProfile

    suspend fun save(id: Long, request: SaveRecommendationsRequest): AppointmentDetail

    /** 주선자가 [rank]위 역을 약속 장소로 정한다. */
    suspend fun confirmPlace(id: Long, rank: Int): AppointmentDetail

    /** 정한 약속 장소를 해제한다. */
    suspend fun clearPlace(id: Long): AppointmentDetail

    /** 주선자가 지도에서 고른 가게를 약속 식당으로 정한다. */
    suspend fun confirmRestaurant(id: Long, place: MeetingPlace): AppointmentDetail

    /** 정한 약속 식당을 해제한다. */
    suspend fun clearRestaurant(id: Long): AppointmentDetail

    /** 지도에서 누른 가게(카카오 장소 [poiId])의 이름·분류·주소·링크를 찾는다. 못 찾으면 null이고, 네트워크 오류는 예외다. */
    suspend fun lookupPlace(poiId: String, lat: Double, lng: Double): MeetingPlace?
}

data class MyProfile(val userId: Long, val home: LatLng?)

/**
 * "추천 받기"(FR-R-01, FR-R-06): 약속 정보를 읽고 → 출발지가 정해진 참여자가 2명 이상인지 보고 → 추천을 계산하고 → 서버에 저장한다.
 *
 * 출발지를 입력하지 않은 참여자는 집 좌표를 쓰는데, 앱이 아는 집 좌표는 내 것뿐이다(서버가 다른 사람의 집은 주지 않는다).
 * 그래서 다른 참여자가 출발지를 입력하지 않았으면 그 사람은 계산에서 빠지고 [RunRecommendationResult.NotEnoughStartPoints]에 이름이 담긴다.
 */
class RunRecommendationUseCase @Inject constructor(
    private val gateway: RecommendationGateway,
    private val recommender: Recommender,
) {
    suspend operator fun invoke(appointmentId: Long): RunRecommendationResult = try {
        // 카카오가 응답하지 않아도 로딩이 끝나지 않는 일이 없게 전체 시간에 상한을 둔다(NFR-02, NFR-06).
        // withTimeout 대신 OrNull을 쓰는 이유: 시간 초과 예외는 코루틴 취소 예외라 아래 catch가 다시 던져 버린다.
        withTimeoutOrNull(TIMEOUT_MS) { run(appointmentId) }
            ?: RunRecommendationResult.Failed(AppError(AppError.Kind.NETWORK, message = "추천 계산 시간이 초과되었습니다"))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        RunRecommendationResult.Failed(e.toAppError())
    }

    private suspend fun run(appointmentId: Long): RunRecommendationResult {
        val appointment = gateway.appointment(appointmentId)
        val me = gateway.me()

        val starts = mutableListOf<StartPointUsed>()
        val missing = mutableListOf<String?>()
        for (p in appointment.participants) {
            val start = p.start
            val own = start?.takeUnless { it.fromHome }?.let { LatLng(it.lat, it.lng) }
            when {
                own != null -> starts += StartPointUsed(p.userId, p.nickname, own, fromHome = false)
                // 내 집은 정확한 좌표를 쓰고, 다른 참여자는 서버가 뭉뚱그려 준 집 근처 좌표를 쓴다.
                p.userId == me.userId && me.home != null -> starts += StartPointUsed(p.userId, p.nickname, me.home, fromHome = true)
                start != null -> starts += StartPointUsed(p.userId, p.nickname, LatLng(start.lat, start.lng), fromHome = true)
                else -> missing += p.nickname
            }
        }
        if (starts.size < MIN_START_POINTS) return RunRecommendationResult.NotEnoughStartPoints(starts.size, missing)

        val keywords = KeywordWeight.fromParticipants(appointment.participants.map { it.keywords })
        return when (val result = recommender.recommend(RecommendationInput(starts.map { it.location }, keywords))) {
            is RecommendationResult.NoCandidates -> RunRecommendationResult.NoCandidates(result.searchedRadiiM)
            is RecommendationResult.Success -> {
                val saved = gateway.save(appointmentId, SaveRecommendationsRequest(result.stations.toSaveItems()))
                RunRecommendationResult.Saved(result, starts, saved)
            }
        }
    }

    private companion object {
        const val MIN_START_POINTS = 2

        /** 목표는 10초(NFR-02)지만 느린 망에서도 끝나게 여유를 둔 한계. */
        const val TIMEOUT_MS = 30_000L
    }
}

/** 서버 검증 한도(식당 30건, 이름 길이, 점수 0~1)에 맞춰 저장 요청으로 바꾼다. 한도를 넘기면 서버가 400을 주기 때문이다. */
internal fun List<RecommendedStation>.toSaveItems(): List<SaveRecommendationItem> =
    take(RecommendationLimits.MAX_ITEMS).mapIndexed { index, s ->
        SaveRecommendationItem(
            rank = index + 1,
            stationName = s.station.name.trim().take(RecommendationLimits.MAX_STATION_NAME),
            stationLat = s.station.location.lat,
            stationLng = s.station.location.lng,
            maxDistanceM = s.maxDistanceM,
            gapM = s.gapM,
            matchedCount = s.matchedCount,
            score = s.score.coerceIn(0.0, 1.0),
            restaurants = s.restaurants
                .filter { it.name.isNotBlank() }
                .take(RecommendationLimits.MAX_RESTAURANTS)
                .map {
                    SavedRestaurant(
                        name = it.name.trim().take(RecommendationLimits.MAX_RESTAURANT_NAME),
                        category = it.category.trim().take(RecommendationLimits.MAX_RESTAURANT_CATEGORY),
                        address = it.address.trim().take(RecommendationLimits.MAX_RESTAURANT_ADDRESS),
                        lat = it.location?.lat,
                        lng = it.location?.lng,
                        placeUrl = it.placeUrl.trim().take(RecommendationLimits.MAX_RESTAURANT_URL),
                    )
                },
        )
    }
