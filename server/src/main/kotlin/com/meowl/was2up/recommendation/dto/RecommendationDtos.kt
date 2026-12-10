package com.meowl.was2up.recommendation.dto

import jakarta.validation.Valid
import jakarta.validation.constraints.DecimalMax
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.PositiveOrZero
import jakarta.validation.constraints.Size

/** 앱이 계산한 상위 N개 추천 결과(FR-R-06). 저장하면 기존 결과를 모두 덮어쓴다. */
data class SaveRecommendationsRequest(
    @field:NotEmpty
    @field:Size(max = MAX_ITEMS)
    @field:Valid
    val items: List<RecommendationItemRequest>,
) {
    companion object {
        /** 앱 추천 설정의 `topN`과 같다(SRS 5.3). */
        const val MAX_ITEMS = 5
    }
}

data class RecommendationItemRequest(
    @field:Min(1)
    @field:Max(SaveRecommendationsRequest.MAX_ITEMS.toLong())
    val rank: Int,
    @field:NotBlank
    @field:Size(max = 100)
    val stationName: String,
    @field:DecimalMin("-90.0")
    @field:DecimalMax("90.0")
    val stationLat: Double,
    @field:DecimalMin("-180.0")
    @field:DecimalMax("180.0")
    val stationLng: Double,
    @field:PositiveOrZero
    val maxDistanceM: Double,
    @field:PositiveOrZero
    val gapM: Double,
    @field:PositiveOrZero
    val matchedCount: Int,
    @field:DecimalMin("0.0")
    @field:DecimalMax("1.0")
    val score: Double,
    @field:Size(max = 30)
    @field:Valid
    val restaurants: List<RestaurantItemRequest> = emptyList(),
)

data class RestaurantItemRequest(
    @field:NotBlank
    @field:Size(max = 100)
    val name: String,
    @field:Size(max = 200)
    val category: String = "",
    @field:Size(max = 255)
    val address: String = "",
    @field:DecimalMin("-90.0")
    @field:DecimalMax("90.0")
    val lat: Double? = null,
    @field:DecimalMin("-180.0")
    @field:DecimalMax("180.0")
    val lng: Double? = null,
    @field:Size(max = 300)
    val placeUrl: String = "",
)
