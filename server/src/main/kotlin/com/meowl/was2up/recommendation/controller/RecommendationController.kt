package com.meowl.was2up.recommendation.controller

import com.meowl.was2up.appointment.dto.AppointmentDetailResponse
import com.meowl.was2up.auth.controller.userId
import com.meowl.was2up.recommendation.dto.SaveRecommendationsRequest
import com.meowl.was2up.recommendation.service.RecommendationService
import jakarta.validation.Valid
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/appointments/{appointmentId}/recommendations")
class RecommendationController(
    private val recommendationService: RecommendationService,
) {
    @PutMapping
    fun save(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable appointmentId: Long,
        @Valid @RequestBody request: SaveRecommendationsRequest,
    ): AppointmentDetailResponse = recommendationService.save(jwt.userId(), appointmentId, request)
}
