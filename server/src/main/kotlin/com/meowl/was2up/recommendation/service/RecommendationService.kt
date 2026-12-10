package com.meowl.was2up.recommendation.service

import com.meowl.was2up.appointment.dto.AppointmentDetailResponse
import com.meowl.was2up.appointment.dto.RestaurantResponse
import com.meowl.was2up.appointment.entity.Appointment
import com.meowl.was2up.appointment.entity.AppointmentStatus
import com.meowl.was2up.appointment.service.AppointmentService
import com.meowl.was2up.common.error.ApiException
import com.meowl.was2up.common.error.ErrorCode
import com.meowl.was2up.recommendation.dto.RecommendationItemRequest
import com.meowl.was2up.recommendation.dto.SaveRecommendationsRequest
import com.meowl.was2up.recommendation.entity.Recommendation
import com.meowl.was2up.recommendation.repository.RecommendationRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.json.JsonMapper
import java.time.Clock
import java.time.Instant

/** 앱이 계산한 추천 결과를 저장한다. 서버는 값을 다시 계산하지 않고 모양만 검증한다(SRS 3장). */
@Service
class RecommendationService(
    private val appointmentService: AppointmentService,
    private val recommendations: RecommendationRepository,
    private val jsonMapper: JsonMapper,
    private val clock: Clock,
) {
    /**
     * 참여자 누구나 저장할 수 있다. 약속당 최신 결과만 남기므로 기존 결과를 지우고 새로 넣는다(FR-R-06).
     * 취소된 약속에는 저장할 수 없다.
     */
    @Transactional
    fun save(
        userId: Long,
        appointmentId: Long,
        request: SaveRecommendationsRequest,
    ): AppointmentDetailResponse {
        val appointment = appointmentService.requireParticipant(appointmentId, userId)
        if (appointment.status == AppointmentStatus.CANCELED) {
            throw ApiException(ErrorCode.APPOINTMENT_CANCELED)
        }
        requireConsecutiveRanks(request.items)

        // 새로 계산하면 순위가 바뀌므로 이전에 정한 약속 장소는 해제한다.
        appointment.clearConfirmedStation()
        recommendations.deleteByAppointmentId(appointmentId)
        // 같은 순위로 다시 넣을 때 (약속, 순위) 유일 제약에 걸리지 않도록 삭제를 먼저 DB에 반영한다.
        recommendations.flush()
        val computedAt = Instant.now(clock)
        recommendations.saveAll(request.items.sortedBy { it.rank }.map { it.toEntity(appointment, computedAt) })
        recommendations.flush()
        return appointmentService.getDetail(userId, appointmentId)
    }

    /** 순위는 1부터 빠짐없이 이어져야 한다(예: 1, 2, 3). */
    private fun requireConsecutiveRanks(items: List<RecommendationItemRequest>) {
        val ranks = items.map { it.rank }.sorted()
        if (ranks != (1..items.size).toList()) {
            throw ApiException(ErrorCode.INVALID_REQUEST, "rank는 1부터 겹치지 않게 이어져야 합니다.")
        }
    }

    private fun RecommendationItemRequest.toEntity(
        appointment: Appointment,
        computedAt: Instant,
    ) = Recommendation(
        appointment = appointment,
        rank = rank,
        stationName = stationName.trim(),
        stationLat = stationLat,
        stationLng = stationLng,
        maxDistanceM = maxDistanceM,
        gapM = gapM,
        matchedCount = matchedCount,
        score = score,
        restaurantsJson = jsonMapper.writeValueAsString(restaurants.map { RestaurantResponse(it.name.trim(), it.category.trim(), it.address.trim(), it.lat, it.lng, it.placeUrl.trim()) }),
        computedAt = computedAt,
    )
}
