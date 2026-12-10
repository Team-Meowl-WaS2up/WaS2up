package com.meowl.was2up.appointment.domain

import java.time.Instant

/** 화면에 보이는 약속 상태(FR-A-10). 서버가 저장 상태와 시작 시각으로 계산해 내려준다. */
enum class AppointmentPhase { UPCOMING, PAST, CANCELED }

/** 홈 목록 필터. 서버 `GET /appointments?filter=`와 같다. PAST에는 취소된 약속도 들어간다. */
enum class AppointmentFilter { UPCOMING, PAST }

/** 홈 목록의 카드 한 장(서버 AppointmentSummaryResponse). */
data class AppointmentSummary(
    val id: Long,
    val title: String,
    val startsAt: Instant,
    val phase: AppointmentPhase,
    /** 모든 참여자 키워드의 합집합(가나다순). */
    val keywords: List<String>,
    /** 주선자를 포함한 참여자 수(서버 invitedCount). */
    val participantCount: Int,
    /** 주선자가 아직 프로필을 입력하지 않았으면 null. */
    val hostNickname: String?,
)

data class StartPoint(
    val label: String?,
    val address: String?,
    val lat: Double,
    val lng: Double,
    /** 직접 정한 출발지가 아니라 서버가 집 근처 위치로 채운 값. 내 화면에서는 "정하지 않음"으로 다룬다. */
    val fromHome: Boolean = false,
)

data class Participant(
    val userId: Long,
    val nickname: String?,
    val isHost: Boolean,
    /** 약속별 출발지. 입력하지 않았으면 서버가 집 근처 좌표를 `fromHome`으로 채우고, 집도 없으면 null. */
    val start: StartPoint?,
    val keywords: List<String>,
    /** 로그인한 사용자 본인인지. 데이터 계층이 내 ID와 비교해 채운다. */
    val isMe: Boolean = false,
)

/** 저장된 추천 결과 한 줄. 추천 결과 화면(Y6)에서 필드를 더 쓴다. */
data class RecommendedStation(
    val rank: Int,
    val stationName: String,
)

/** 지도에서 고른 가게. 추천 결과에 없는 곳도 되므로 좌표와 카카오맵 링크를 함께 가진다. 분류·주소·링크는 못 찾았으면 빈 문자열이다. */
data class MeetingPlace(
    val name: String,
    val category: String,
    val address: String,
    val lat: Double,
    val lng: Double,
    val placeUrl: String,
)

/** 약속 상세(서버 AppointmentDetailResponse). */
data class AppointmentDetail(
    val id: Long,
    val title: String,
    val startsAt: Instant,
    val phase: AppointmentPhase,
    /** 로그인한 사용자가 주선자인지. 서버 hostId와 내 ID를 비교해 데이터 계층에서 채운다. */
    val isHost: Boolean,
    val keywords: List<String>,
    val participants: List<Participant>,
    /** 순위 순. 추천 전에는 빈 목록이다. */
    val recommendations: List<RecommendedStation>,
    /** 주선자가 정한 약속 장소(역 이름). 정하기 전에는 null이다. */
    val confirmedStationName: String? = null,
    /** 초대 링크에 쓰는 코드. */
    val inviteCode: String = "",
    /** 주선자가 지도에서 고른 약속 식당. 고르기 전에는 null이다. */
    val confirmedRestaurant: MeetingPlace? = null,
)

/** 추천을 실행하려면 참여자가 이만큼 있어야 한다(FR-R-01). */
const val MIN_PARTICIPANTS_FOR_RECOMMENDATION = 2

/** 아직 추천하지 않은 예정 약속이고 참여자가 충분하면 추천을 받을 수 있다. */
val AppointmentDetail.canRequestRecommendation: Boolean
    get() = phase == AppointmentPhase.UPCOMING &&
        recommendations.isEmpty() &&
        participants.size >= MIN_PARTICIPANTS_FOR_RECOMMENDATION

class AppointmentNotFoundException(id: Long) : Exception("Appointment $id not found")
