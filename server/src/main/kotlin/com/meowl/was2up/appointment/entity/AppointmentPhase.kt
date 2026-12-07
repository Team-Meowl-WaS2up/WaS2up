package com.meowl.was2up.appointment.entity

import java.time.Instant

/**
 * 화면에 보여 주는 약속 상태(FR-A-10). DB에는 저장하지 않고 [AppointmentStatus]와 시작 시각으로 그때그때 계산한다.
 */
enum class AppointmentPhase {
    UPCOMING,
    PAST,
    CANCELED,
    ;

    companion object {
        /** 취소가 가장 우선이다. 시작 시각이 [now]와 같거나 이전이면 지난 약속이다. */
        fun of(
            status: AppointmentStatus,
            startsAt: Instant,
            now: Instant,
        ): AppointmentPhase =
            when {
                status == AppointmentStatus.CANCELED -> CANCELED
                startsAt.isAfter(now) -> UPCOMING
                else -> PAST
            }
    }
}
