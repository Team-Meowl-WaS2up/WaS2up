package com.meowl.was2up.navigation

import kotlinx.serialization.Serializable

// 화면 경로(SRS 6장 SCR-01~08). Navigation Compose의 타입 안전 경로를 쓴다.
// 약속 ID는 서버 appointments.id와 같다.

/** SCR-01 로그인·프로필 입력 */
@Serializable
data object LoginRoute

/** SCR-01 프로필 입력(처음 로그인한 사용자) */
@Serializable
data object ProfileSetupRoute

/** 메인(인사말과 곧 다가오는 약속). 로그인한 뒤 처음 보이는 화면이다. */
@Serializable
data object MainRoute

/** 초대 링크로 들어온 약속 참여. [code]는 약속의 초대 코드다. */
@Serializable
data class JoinRoute(val code: String)

/** SCR-02 홈(약속 목록) */
@Serializable
data object HomeRoute

/** SCR-03 약속 상세(약속 카드) */
@Serializable
data class AppointmentDetailRoute(val appointmentId: Long)

/** SCR-04 약속 생성·수정. [appointmentId]가 null이면 생성이다. */
@Serializable
data class AppointmentEditRoute(val appointmentId: Long? = null)

/** SCR-05 친구 초대 */
@Serializable
data class InviteRoute(val appointmentId: Long)

/** SCR-06 내 출발지·키워드 */
@Serializable
data class DepartureRoute(val appointmentId: Long)

/** SCR-07 추천 결과 */
@Serializable
data class RecommendationRoute(val appointmentId: Long)

/** SCR-08 설정 */
@Serializable
data object SettingsRoute
