package com.meowl.was2up.appointment

import com.meowl.was2up.appointment.domain.Appointment
import com.meowl.was2up.appointment.domain.AppointmentStatus
import com.meowl.was2up.appointment.domain.Participant
import java.time.Duration
import java.time.Instant

val NOW: Instant = Instant.parse("2026-12-07T03:00:00Z")

fun appointment(
    id: Long,
    startsIn: Duration = Duration.ofDays(1),
    status: AppointmentStatus = AppointmentStatus.ACTIVE,
    participantCount: Int = 2,
    recommendedStation: String? = null,
) = Appointment(
    id = id,
    title = "약속 $id",
    startsAt = NOW + startsIn,
    status = status,
    isHost = false,
    participants = List(participantCount) { Participant(userId = it.toLong(), nickname = "친구$it", isHost = it == 0) },
    recommendedStation = recommendedStation,
)
