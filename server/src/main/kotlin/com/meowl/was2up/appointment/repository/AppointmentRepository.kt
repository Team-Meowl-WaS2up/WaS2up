package com.meowl.was2up.appointment.repository

import com.meowl.was2up.appointment.entity.Appointment
import org.springframework.data.jpa.repository.JpaRepository

interface AppointmentRepository : JpaRepository<Appointment, Long>
