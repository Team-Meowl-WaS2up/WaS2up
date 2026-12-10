package com.meowl.was2up.appointment.dto

import com.fasterxml.jackson.annotation.JsonProperty
import com.meowl.was2up.appointment.entity.AppointmentPhase
import jakarta.validation.constraints.DecimalMax
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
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

/** 추천 결과 중 [rank]위 역을 약속 장소로 정한다. */
data class ConfirmPlaceRequest(
    @field:Min(1)
    @field:Max(5)
    val rank: Int,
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
    /** 초대 링크에 쓰는 코드. */
    val inviteCode: String,
    val keywords: List<String>,
    val participants: List<ParticipantResponse>,
    /** 주선자가 정한 약속 장소(역). 정하기 전에는 null이다. */
    val confirmedStation: ConfirmedStationResponse?,
    /** 주선자가 지도에서 고른 약속 식당. 고르기 전에는 null이다. */
    val confirmedRestaurant: ConfirmedRestaurantResponse?,
    /** 순위 순. 추천 전에는 빈 목록이다(FR-A-03). */
    val recommendations: List<RecommendationResponse>,
)

data class JoinAppointmentRequest(
    @field:jakarta.validation.constraints.NotBlank
    @field:jakarta.validation.constraints.Size(max = 32)
    val code: String,
)

/** 주선자가 고른 식당. 추천 결과에 없는 가게도 되므로 앱이 지도에서 얻은 값을 그대로 받는다. */
data class ConfirmRestaurantRequest(
    @field:jakarta.validation.constraints.NotBlank
    @field:jakarta.validation.constraints.Size(max = 100)
    val name: String,
    @field:jakarta.validation.constraints.Size(max = 100)
    val category: String? = null,
    @field:jakarta.validation.constraints.Size(max = 255)
    val address: String? = null,
    @field:jakarta.validation.constraints.DecimalMin("-90.0")
    @field:jakarta.validation.constraints.DecimalMax("90.0")
    val lat: Double,
    @field:jakarta.validation.constraints.DecimalMin("-180.0")
    @field:jakarta.validation.constraints.DecimalMax("180.0")
    val lng: Double,
    @field:jakarta.validation.constraints.Size(max = 300)
    val placeUrl: String? = null,
)

data class ConfirmedRestaurantResponse(
    val name: String,
    val category: String,
    val address: String,
    val lat: Double,
    val lng: Double,
    val placeUrl: String,
)

data class ConfirmedStationResponse(
    val stationName: String,
    val lat: Double,
    val lng: Double,
)

data class ParticipantResponse(
    val userId: Long,
    val nickname: String?,
    @get:JsonProperty("isHost")
    val isHost: Boolean,
    /**
     * 추천 계산에 쓸 출발지. 직접 입력했으면 그 값이고, 입력하지 않았으면 서버가 프로필의 집 좌표를 대신 채운다(`fromHome=true`).
     * 집 좌표는 개인정보라 약 1km 격자로 뭉뚱그리고 주소 문자열은 주지 않는다. 집도 없으면 null이다.
     */
    val start: StartPointResponse?,
    val keywords: List<String>,
)

data class StartPointResponse(
    val label: String?,
    val address: String?,
    val lat: Double,
    val lng: Double,
    /** true면 입력한 출발지가 아니라 서버가 집 근처 위치로 채운 값이다(label·address 없음). */
    val fromHome: Boolean = false,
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
    /** 도로명·지번 주소. 모르면 빈 문자열(이전에 저장된 결과). */
    val address: String = "",
    /** 지도에 핀을 찍을 위치. 모르면 null이다. */
    val lat: Double? = null,
    val lng: Double? = null,
    /** 카카오맵 장소 페이지(리뷰·평점은 여기서 본다). 모르면 빈 문자열. */
    val placeUrl: String = "",
)
