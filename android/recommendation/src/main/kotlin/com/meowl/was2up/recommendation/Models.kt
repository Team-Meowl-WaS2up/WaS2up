package com.meowl.was2up.recommendation

/** 위도(lat)와 경도(lng). 카카오 API의 x/y 변환은 kakao 패키지 한 곳에서만 한다. */
data class LatLng(val lat: Double, val lng: Double)

/**
 * 지하철역. 카카오는 노선마다 따로 돌려주므로(`강남역 2호선`, `강남역 신분당선`) 추천에서는 역 이름([name])으로 합치고
 * 노선은 [lines]에 모아 둔다.
 */
data class Station(val name: String, val location: LatLng, val lines: List<String> = emptyList())

/** 추천 역 근처 음식점. 지도에 핀을 찍으려고 위치를, 상세에서 보이려고 주소와 장소 페이지 링크를 함께 가진다. */
data class Restaurant(
    val name: String,
    val category: String,
    val location: LatLng? = null,
    val address: String = "",
    val placeUrl: String = "",
)

/** 한 키워드로 검색한 음식점 결과. [totalCount]는 일치한 전체 수, [restaurants]는 그중 일부 목록. */
data class FoodSearchResult(val totalCount: Int, val restaurants: List<Restaurant>)

/** 참여자 키워드와 그 키워드를 고른 참여자 수(가중치). */
data class KeywordWeight(val keyword: String, val weight: Int) {
    companion object {
        /** 참여자별 키워드 목록을 합쳐 가중치(고른 사람 수)를 계산한다. 같은 사람이 같은 키워드를 중복해도 1로 센다. */
        fun fromParticipants(keywordsByParticipant: List<List<String>>): List<KeywordWeight> =
            keywordsByParticipant
                .flatMap { list -> list.map { it.trim() }.filter { it.isNotEmpty() }.distinct() }
                .groupingBy { it }
                .eachCount()
                .map { KeywordWeight(it.key, it.value) }
                .sortedWith(compareByDescending<KeywordWeight> { it.weight }.thenBy { it.keyword })
    }
}

data class RecommendationInput(
    val startPoints: List<LatLng>,
    val keywords: List<KeywordWeight> = emptyList(),
)

data class RecommendedStation(
    val rank: Int,
    val station: Station,
    /** 입력의 출발지 순서와 같은 참여자별 직선거리(m). */
    val distancesM: List<Double>,
    val maxDistanceM: Double,
    /** 최대 거리 - 최소 거리(m). */
    val gapM: Double,
    /** 키워드별 일치 식당 수(상한 적용 후). 음식 검색을 하지 않은 키워드는 없다. */
    val matchedCounts: Map<String, Int>,
    val matchedCount: Int,
    val restaurants: List<Restaurant>,
    /** 0~1, 클수록 공평하다. */
    val fairnessScore: Double,
    /** 0~1, 클수록 키워드와 잘 맞는다. */
    val foodScore: Double,
    val score: Double,
)

sealed interface RecommendationResult {
    data class Success(
        val center: LatLng,
        val searchRadiusM: Int,
        /** 음식점 검색이 실패해 공평성만으로 정렬했으면 false(화면에 "음식 정보 없음" 표시). */
        val foodInfoAvailable: Boolean,
        val stations: List<RecommendedStation>,
    ) : RecommendationResult

    /** 확대한 반경까지 후보 역이 하나도 없다. */
    data class NoCandidates(val center: LatLng, val searchedRadiiM: List<Int>) : RecommendationResult
}

/** 장소 검색 호출 실패(네트워크, 인증, 할당량 등). 구현체는 이 타입으로 감싸 던진다. */
open class PlaceSearchException(message: String, cause: Throwable? = null) : Exception(message, cause)
