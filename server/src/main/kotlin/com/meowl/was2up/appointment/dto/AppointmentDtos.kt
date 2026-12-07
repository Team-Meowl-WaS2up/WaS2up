package com.meowl.was2up.appointment.dto

import com.fasterxml.jackson.annotation.JsonProperty
import com.meowl.was2up.appointment.entity.AppointmentPhase
import jakarta.validation.constraints.DecimalMax
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.Instant

/** 약속 생성(FR-A-01). 시각은 UTC ISO-8601이다. */
data class CreateAppointmentRequest(
    @field:NotBlank
    @field:Size(max = 100)
    val title: String,
    val startsAt: Instant,
)

/** 약속 수정(FR-A-04). 보낸 항목만 바꾸고, 둘 다 없으면 400이다. */
data class UpdateAppointmentRequest(
    @field:Size(max = 100)
    val title: String? = null,
    val startsAt: Instant? = null,
)

/** 약속에 사용자를 초대한다(FR-A-07). 수락 단계 없이 바로 참여자가 된다. */
data class InviteParticipantRequest(
    val userId: Long,
)

/**
 * 내 출발지와 음식 키워드를 한 번에 통째로 교체한다(FR-A-08, FR-A-09).
 * 출발지를 비우려면 `startLat`, `startLng`를 null로 보낸다(그러면 앱이 집 좌표를 쓴다). 둘은 함께 있거나 함께 없어야 한다.
 */
data class UpdateMyParticipationRequest(
    @field:Size(max = 100)
    val startLabel: String? = null,
    @field:Size(max = 255)
    val startAddress: String? = null,
    @field:DecimalMin("-90.0")
    @field:DecimalMax("90.0")
    val startLat: Double? = null,
    @field:DecimalMin("-180.0")
    @field:DecimalMax("180.0")
    val startLng: Double? = null,
    /** 필수다. 빈 목록을 보내면 키워드를 모두 지운다. */
    @field:Size(max = 20)
    val keywords: List<String>,
)

/** 홈 목록의 카드 한 장(FR-A-02). */
data class AppointmentSummaryResponse(
    val id: Long,
    val title: String,
    val startsAt: Instant,
    val status: AppointmentPhase,
    /** 모든 참여자 키워드의 합집합(가나다순). */
    val keywords: List<String>,
    val invitedCount: Int,
    val hostNickname: String?,
)

data class AppointmentDetailResponse(
    val id: Long,
    val title: String,
    val startsAt: Instant,
    val status: AppointmentPhase,
    val hostId: Long,
    val keywords: List<String>,
    val participants: List<ParticipantResponse>,
    /** 순위 순. 추천 전에는 빈 목록이다(FR-A-03). */
    val recommendations: List<RecommendationResponse>,
)

data class ParticipantResponse(
    val userId: Long,
    val nickname: String?,
    @get:JsonProperty("isHost")
    val isHost: Boolean,
    /** 약속별 출발지. 입력하지 않았으면 null이고, 앱이 사용자의 집 좌표를 대신 쓴다. */
    val start: StartPointResponse?,
    val keywords: List<String>,
)

data class StartPointResponse(
    val label: String?,
    val address: String?,
    val lat: Double,
    val lng: Double,
)

data class RecommendationResponse(
    val rank: Int,
    val stationName: String,
    val stationLat: Double,
    val stationLng: Double,
    val maxDistanceM: Double,
    val gapM: Double,
    val matchedCount: Int,
    val score: Double,
    val restaurants: List<RestaurantResponse>,
    val computedAt: Instant,
)

data class RestaurantResponse(
    val name: String,
    val category: String,
)
