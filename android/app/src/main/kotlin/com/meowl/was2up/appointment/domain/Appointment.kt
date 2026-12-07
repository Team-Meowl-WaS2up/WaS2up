package com.meowl.was2up.appointment.domain

import java.time.Instant

/** 서버에 저장되는 약속 상태(SRS 7.1). 화면의 예정·지난 구분은 [phaseAt]으로 계산한다. */
enum class AppointmentStatus { ACTIVE, CANCELED }

data class Participant(
    val userId: Long,
    val nickname: String,
    val isHost: Boolean,
)

data class Appointment(
    val id: Long,
    val title: String,
    val startsAt: Instant,
    val status: AppointmentStatus,
    /** 로그인한 사용자가 이 약속의 주선자인지. 주선자 전용 동작(초대·수정)에 쓴다. */
    val isHost: Boolean,
    val participants: List<Participant>,
    /** 저장된 추천 결과의 1위 역 이름. 추천을 아직 하지 않았으면 null. */
    val recommendedStation: String? = null,
)

/** 약속 카드에 보이는 상태(FR-A-03). [isUpcoming]이 true면 홈의 "예정" 탭에 들어간다. */
enum class AppointmentPhase(val isUpcoming: Boolean) {
    NEEDS_PARTICIPANTS(isUpcoming = true),
    READY(isUpcoming = true),
    RECOMMENDED(isUpcoming = true),
    PAST(isUpcoming = false),
    CANCELED(isUpcoming = false),
}

/** 추천을 실행하려면 참여자가 이만큼 있어야 한다(FR-R-01). */
const val MIN_PARTICIPANTS_FOR_RECOMMENDATION = 2

fun Appointment.phaseAt(now: Instant): AppointmentPhase = when {
    status == AppointmentStatus.CANCELED -> AppointmentPhase.CANCELED
    !startsAt.isAfter(now) -> AppointmentPhase.PAST
    recommendedStation != null -> AppointmentPhase.RECOMMENDED
    participants.size < MIN_PARTICIPANTS_FOR_RECOMMENDATION -> AppointmentPhase.NEEDS_PARTICIPANTS
    else -> AppointmentPhase.READY
}

class AppointmentNotFoundException(id: Long) : Exception("Appointment $id not found")
