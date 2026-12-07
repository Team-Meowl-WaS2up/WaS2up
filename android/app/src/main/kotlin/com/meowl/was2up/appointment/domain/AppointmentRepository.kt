package com.meowl.was2up.appointment.domain

interface AppointmentRepository {
    /** 내가 참여한 약속(주선·초대 모두). 정렬은 서버를 따른다: 예정은 가까운 순, 지난 약속은 최근 순. */
    suspend fun getAppointments(filter: AppointmentFilter): List<AppointmentSummary>

    /** @throws AppointmentNotFoundException 약속이 없거나 내가 참여자가 아니면 */
    suspend fun getAppointment(id: Long): AppointmentDetail
}
