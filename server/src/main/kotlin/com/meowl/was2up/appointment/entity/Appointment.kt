package com.meowl.was2up.appointment.entity

import com.meowl.was2up.user.entity.User
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "appointments")
class Appointment(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "host_id", nullable = false)
    var host: User,
    @Column(nullable = false, length = 100)
    var title: String,
    @Column(name = "starts_at", nullable = false)
    var startsAt: Instant,
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var status: AppointmentStatus = AppointmentStatus.ACTIVE,
    /** 주선자가 확정한 약속 장소(역). 확정 전에는 null이다. */
    @Column(name = "confirmed_station_name", length = 100)
    var confirmedStationName: String? = null,
    @Column(name = "confirmed_station_lat")
    var confirmedStationLat: Double? = null,
    @Column(name = "confirmed_station_lng")
    var confirmedStationLng: Double? = null,
    /** 초대 링크에 들어가는 코드. 약속을 만들 때 정해지고 바뀌지 않는다. */
    /** 주선자가 지도에서 고른 약속 식당. 고르기 전에는 모두 null이다. 추천과 별개라 다시 계산해도 남는다. */
    @Column(name = "confirmed_restaurant_name", length = 100)
    var confirmedRestaurantName: String? = null,
    @Column(name = "confirmed_restaurant_category", length = 100)
    var confirmedRestaurantCategory: String? = null,
    @Column(name = "confirmed_restaurant_address")
    var confirmedRestaurantAddress: String? = null,
    @Column(name = "confirmed_restaurant_lat")
    var confirmedRestaurantLat: Double? = null,
    @Column(name = "confirmed_restaurant_lng")
    var confirmedRestaurantLng: Double? = null,
    @Column(name = "confirmed_restaurant_url", length = 300)
    var confirmedRestaurantUrl: String? = null,
    @Column(name = "invite_code", nullable = false, updatable = false, length = 32)
    var inviteCode: String = newInviteCode(),
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now(),
    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now(),
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    fun clearConfirmedStation() {
        confirmedStationName = null
        confirmedStationLat = null
        confirmedStationLng = null
    }

    fun clearConfirmedRestaurant() {
        confirmedRestaurantName = null
        confirmedRestaurantCategory = null
        confirmedRestaurantAddress = null
        confirmedRestaurantLat = null
        confirmedRestaurantLng = null
        confirmedRestaurantUrl = null
    }

    @PreUpdate
    fun touch() {
        updatedAt = Instant.now()
    }

    companion object {
        fun newInviteCode(): String = java.util.UUID.randomUUID().toString().replace("-", "").take(16)
    }
}
