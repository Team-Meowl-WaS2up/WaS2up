package com.meowl.was2up.recommendation

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

internal object GeoMath {
    private const val EARTH_RADIUS_M = 6_371_008.8

    /** 서울 규모에서는 위도·경도 평균이 중심점으로 충분하다(SRS 2장). */
    fun centroid(points: List<LatLng>): LatLng {
        require(points.isNotEmpty()) { "points must not be empty" }
        return LatLng(points.map { it.lat }.average(), points.map { it.lng }.average())
    }

    /** 두 지점 사이 직선(대원) 거리, 미터. */
    fun distanceM(a: LatLng, b: LatLng): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val h = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLng / 2).pow(2)
        return 2 * EARTH_RADIUS_M * asin(sqrt(h))
    }
}
