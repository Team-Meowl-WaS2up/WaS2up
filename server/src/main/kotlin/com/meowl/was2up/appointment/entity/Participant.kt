package com.meowl.was2up.appointment.entity

import com.meowl.was2up.user.entity.User
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

/** 약속에 참여한 사용자 한 명. 주선자도 한 줄로 들어간다. */
@Entity
@Table(
    name = "participants",
    uniqueConstraints = [UniqueConstraint(columnNames = ["appointment_id", "user_id"])],
)
class Participant(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_id", nullable = false)
    var appointment: Appointment,
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    var user: User,
    /** 출발지가 모두 비어 있으면 앱이 사용자의 집 좌표를 쓴다. */
    @Column(name = "start_label", length = 100)
    var startLabel: String? = null,
    @Column(name = "start_address")
    var startAddress: String? = null,
    @Column(name = "start_lat")
    var startLat: Double? = null,
    @Column(name = "start_lng")
    var startLng: Double? = null,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
}
