package com.meowl.was2up.recommendation

/** 추천 계산이 쓰는 외부 장소 검색. 카카오 Local API 구현은 kakao 패키지에 있고, 테스트는 가짜로 바꾼다. */
interface PlaceSearchClient {
    /** [center] 주변 [radiusM] 안의 지하철역(SW8)을 가까운 순으로 최대 [limit]개. */
    suspend fun searchStations(center: LatLng, radiusM: Int, limit: Int): List<Station>

    /** [center] 주변 [radiusM] 안에서 [keyword]와 맞는 음식점(FD6). */
    suspend fun searchRestaurants(center: LatLng, radiusM: Int, keyword: String): FoodSearchResult
}
