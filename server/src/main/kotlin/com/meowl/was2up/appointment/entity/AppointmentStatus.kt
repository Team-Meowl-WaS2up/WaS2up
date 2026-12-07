package com.meowl.was2up.appointment.entity

/**
 * 저장하는 상태는 두 가지뿐이다. 화면의 upcoming/past는 [ACTIVE]인 약속의 시작 시각을 현재와 비교해 계산한다(SRS 7.1).
 */
enum class AppointmentStatus {
    ACTIVE,
    CANCELED,
}
