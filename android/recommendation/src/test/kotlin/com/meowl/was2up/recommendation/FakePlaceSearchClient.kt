package com.meowl.was2up.recommendation

import java.util.concurrent.CopyOnWriteArrayList

/** 테스트용 장소 검색. 반경별 역 목록과 (역 이름, 키워드)별 식당 수를 직접 지정한다. */
class FakePlaceSearchClient(
    private val stationsByRadius: Map<Int, List<Station>> = emptyMap(),
    private val foodCounts: Map<Pair<String, String>, Int> = emptyMap(),
    private val failFood: Boolean = false,
    /** (역 이름, 키워드)별로 가장 가까운 식당까지의 거리(m). 지정하면 식당 위치를 그만큼 북쪽에 둔다. */
    private val nearestRestaurantM: Map<Pair<String, String>, Double> = emptyMap(),
) : PlaceSearchClient {
    val stationRadiiCalled = CopyOnWriteArrayList<Int>()
    val foodCalls = CopyOnWriteArrayList<Pair<LatLng, String>>()

    override suspend fun searchStations(center: LatLng, radiusM: Int, limit: Int): List<Station> {
        stationRadiiCalled += radiusM
        return stationsByRadius[radiusM].orEmpty().take(limit)
    }

    override suspend fun searchRestaurants(center: LatLng, radiusM: Int, keyword: String): FoodSearchResult {
        foodCalls += center to keyword
        if (failFood) throw PlaceSearchException("fake food failure")
        val stationName = stationsByRadius.values.flatten().first { it.location == center }.name
        val n = foodCounts[stationName to keyword] ?: 0
        val nearest = nearestRestaurantM[stationName to keyword]
        return FoodSearchResult(
            n,
            List(minOf(n, 3)) {
                val location = nearest?.let { m -> LatLng(center.lat + (m + it * 10) / METERS_PER_DEGREE_LAT, center.lng) }
                Restaurant("$stationName-$keyword-$it", "음식점 > $keyword", location)
            },
        )
    }

    private companion object {
        const val METERS_PER_DEGREE_LAT = 111_195.0
    }
}
