package com.meowl.was2up.appointment.domain

import java.time.Instant

/** 약속 이름 최대 길이. 서버 검증(`@Size(max = 100)`)과 같다. */
const val APPOINTMENT_TITLE_MAX_LENGTH = 100

/**
 * 약속 생성·수정·취소·삭제(FR-A-01, FR-A-04, FR-A-05, FR-A-06).
 * 실패는 [com.meowl.was2up.common.network.AppError]로 던진다. 서버 오류 코드는 [AppointmentErrorCode]에 있다.
 */
interface AppointmentEditRepository {
    /** 나를 주선자로 약속을 만든다. [startsAt]은 지금보다 뒤여야 한다. */
    suspend fun createAppointment(title: String, startsAt: Instant): AppointmentDetail

    /** 주선자만, 예정 약속만 고칠 수 있다. */
    suspend fun updateAppointment(id: Long, title: String, startsAt: Instant): AppointmentDetail

    /** 주선자만 취소할 수 있다. 취소한 약속은 지난 약속 탭으로 간다. */
    suspend fun cancelAppointment(id: Long)

    /** 주선자만, 취소됐거나 지난 약속만 지울 수 있다. */
    suspend fun deleteAppointment(id: Long)
}

/** 화면이 구분해 안내하는 서버 오류 코드(SRS 7.4). */
object AppointmentErrorCode {
    const val CANCELED = "APPOINTMENT_CANCELED"
    const val NOT_DELETABLE = "APPOINTMENT_NOT_DELETABLE"
}
