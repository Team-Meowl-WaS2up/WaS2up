package com.meowl.was2up.appointment.data

import com.meowl.was2up.common.network.InstantSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import java.time.Instant

/** 서버 약속 API(SRS 7.3). 권한이 없으면 403, 없는 약속은 404 `APPOINTMENT_NOT_FOUND`다. */
interface AppointmentApi {
    /** [filter]는 `upcoming` 또는 `past`. 취소된 약속은 past에 들어간다. */
    @GET("api/v1/appointments")
    suspend fun list(@Query("filter") filter: String): List<AppointmentSummary>

    @POST("api/v1/appointments")
    suspend fun create(@Body request: CreateAppointmentRequest): AppointmentDetail

    @GET("api/v1/appointments/{id}")
    suspend fun detail(@Path("id") id: Long): AppointmentDetail

    @PATCH("api/v1/appointments/{id}")
    suspend fun update(@Path("id") id: Long, @Body request: UpdateAppointmentRequest): AppointmentDetail

    @POST("api/v1/appointments/{id}/cancel")
    suspend fun cancel(@Path("id") id: Long): AppointmentDetail

    /** 취소됐거나 지난 약속만, 주선자만 삭제할 수 있다. 진행 예정이면 409 `APPOINTMENT_NOT_DELETABLE`. */
    @DELETE("api/v1/appointments/{id}")
    suspend fun delete(@Path("id") id: Long)

    @POST("api/v1/appointments/{id}/participants")
    suspend fun invite(@Path("id") id: Long, @Body request: InviteRequest): AppointmentDetail

    @DELETE("api/v1/appointments/{id}/participants/{userId}")
    suspend fun removeParticipant(@Path("id") id: Long, @Path("userId") userId: Long)

    /** 내 출발지와 음식 키워드를 통째로 교체한다. 출발지를 비우려면 좌표를 null로 보낸다. */
    @PUT("api/v1/appointments/{id}/participants/me")
    suspend fun updateMine(@Path("id") id: Long, @Body request: UpdateMyParticipationRequest): AppointmentDetail

    /** 앱이 계산한 상위 N개 추천을 저장한다. 기존 결과는 덮어쓴다. */
    @PUT("api/v1/appointments/{id}/recommendations")
    suspend fun saveRecommendations(@Path("id") id: Long, @Body request: SaveRecommendationsRequest): AppointmentDetail
}

/** 화면에 보이는 약속 상태(FR-A-10). 서버가 시각으로 계산해 준다. */
@Serializable
enum class AppointmentPhase { UPCOMING, PAST, CANCELED }

@Serializable
data class CreateAppointmentRequest(
    val title: String,
    @Serializable(with = InstantSerializer::class) val startsAt: Instant,
)

@Serializable
data class UpdateAppointmentRequest(
    val title: String? = null,
    @Serializable(with = InstantSerializer::class) val startsAt: Instant? = null,
)

@Serializable
data class InviteRequest(val userId: Long)

@Serializable
data class UpdateMyParticipationRequest(
    val startLabel: String? = null,
    val startAddress: String? = null,
    val startLat: Double? = null,
    val startLng: Double? = null,
    /** 필수. 빈 목록이면 키워드를 모두 지운다. 서버 상한은 20개다. */
    val keywords: List<String>,
)

@Serializable
data class AppointmentSummary(
    val id: Long,
    val title: String,
    @Serializable(with = InstantSerializer::class) val startsAt: Instant,
    val status: AppointmentPhase,
    val keywords: List<String> = emptyList(),
    val invitedCount: Int = 0,
    val hostNickname: String? = null,
)

@Serializable
data class AppointmentDetail(
    val id: Long,
    val title: String,
    @Serializable(with = InstantSerializer::class) val startsAt: Instant,
    val status: AppointmentPhase,
    val hostId: Long,
    val keywords: List<String> = emptyList(),
    val participants: List<Participant> = emptyList(),
    /** 순위 순. 추천 전에는 빈 목록이다(FR-A-03). */
    val recommendations: List<SavedRecommendation> = emptyList(),
)

@Serializable
data class Participant(
    val userId: Long,
    val nickname: String? = null,
    @SerialName("isHost") val isHost: Boolean = false,
    /** 약속별 출발지. 입력하지 않았으면 null. */
    val start: StartPoint? = null,
    val keywords: List<String> = emptyList(),
)

@Serializable
data class StartPoint(
    val label: String? = null,
    val address: String? = null,
    val lat: Double,
    val lng: Double,
)

@Serializable
data class SavedRecommendation(
    val rank: Int,
    val stationName: String,
    val stationLat: Double,
    val stationLng: Double,
    val maxDistanceM: Double,
    val gapM: Double,
    val matchedCount: Int,
    val score: Double,
    val restaurants: List<SavedRestaurant> = emptyList(),
    @Serializable(with = InstantSerializer::class) val computedAt: Instant,
)

@Serializable
data class SavedRestaurant(val name: String, val category: String = "")

/** 서버 검증 한도. 넘기면 400이므로 보내기 전에 앱에서 맞춘다. */
object RecommendationLimits {
    const val MAX_ITEMS = 5
    const val MAX_RESTAURANTS = 30
    const val MAX_STATION_NAME = 100
    const val MAX_RESTAURANT_NAME = 100
    const val MAX_RESTAURANT_CATEGORY = 200
}

@Serializable
data class SaveRecommendationsRequest(val items: List<SaveRecommendationItem>)

@Serializable
data class SaveRecommendationItem(
    val rank: Int,
    val stationName: String,
    val stationLat: Double,
    val stationLng: Double,
    val maxDistanceM: Double,
    val gapM: Double,
    val matchedCount: Int,
    val score: Double,
    val restaurants: List<SavedRestaurant> = emptyList(),
)
