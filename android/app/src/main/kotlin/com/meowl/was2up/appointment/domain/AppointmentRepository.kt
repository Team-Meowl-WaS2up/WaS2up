package com.meowl.was2up.appointment.domain

interface AppointmentRepository {
    /** 내가 참여한 약속 전체(주선·초대 모두). */
    suspend fun getAppointments(): List<Appointment>

    /** @throws AppointmentNotFoundException 약속이 없거나 내가 참여자가 아니면 */
    suspend fun getAppointment(id: Long): Appointment
}
