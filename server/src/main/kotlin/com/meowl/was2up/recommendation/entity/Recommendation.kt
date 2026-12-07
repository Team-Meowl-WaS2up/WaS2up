package com.meowl.was2up.recommendation.entity

import com.meowl.was2up.appointment.entity.Appointment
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
import org.hibernate.annotations.ColumnTransformer
import java.time.Instant

/** 앱이 계산해 보낸 추천 역 한 줄. 약속당 최신 결과만 유지한다. */
@Entity
@Table(
    name = "recommendations",
    uniqueConstraints = [UniqueConstraint(columnNames = ["appointment_id", "rank"])],
)
class Recommendation(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_id", nullable = false)
    var appointment: Appointment,
    @Column(nullable = false)
    var rank: Int,
    @Column(name = "station_name", nullable = false, length = 100)
    var stationName: String,
    @Column(name = "station_lat", nullable = false)
    var stationLat: Double,
    @Column(name = "station_lng", nullable = false)
    var stationLng: Double,
    @Column(name = "max_distance_m", nullable = false)
    var maxDistanceM: Double,
    @Column(name = "gap_m", nullable = false)
    var gapM: Double,
    @Column(name = "matched_count", nullable = false)
    var matchedCount: Int,
    @Column(nullable = false)
    var score: Double,
    /** 추천 식당 목록의 JSON 문자열. 변환은 서비스(S6)에서 한다. */
    @Column(name = "restaurants", nullable = false, columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    var restaurantsJson: String = "[]",
    @Column(name = "computed_at", nullable = false)
    var computedAt: Instant = Instant.now(),
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
}
