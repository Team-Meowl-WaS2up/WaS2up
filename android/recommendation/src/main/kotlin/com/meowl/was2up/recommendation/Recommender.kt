package com.meowl.was2up.recommendation

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.math.ln

/**
 * 중간 지점 추천(SRS 5장). Android에 의존하지 않는 순수 Kotlin이며 외부 호출은 [PlaceSearchClient] 뒤에 있다.
 *
 * 1. 출발지 평균을 중심점으로 잡는다.
 * 2. 반경 3km → 5km → 10km 순으로 지하철역 후보를 찾는다.
 * 3. 후보를 공평성 순으로 정렬하고 상위 shortlistSize개만 음식점을 검색한다.
 * 4. 공평성 6 : 음식 일치 4로 합산해 상위 topN개를 돌려준다.
 */
class Recommender(
    private val places: PlaceSearchClient,
    private val config: RecommendationConfig = RecommendationConfig(),
) {
    /**
     * @throws IllegalArgumentException 출발지가 2개 미만일 때
     * @throws PlaceSearchException 역 검색이 실패했을 때(음식점 검색 실패는 공평성 순위로 대체한다)
     */
    suspend fun recommend(input: RecommendationInput): RecommendationResult {
        require(input.startPoints.size >= 2) { "at least 2 start points are required" }

        val center = GeoMath.centroid(input.startPoints)
        val radii = config.searchRadiiM
        var usedRadius = 0
        var candidates = emptyList<Station>()
        for (radius in radii) {
            // 노선별로 나뉜 항목이 합쳐져 줄어드니 여유 있게 받아 온다.
            val found = places.searchStations(center, radius, config.maxCandidates * RAW_FETCH_FACTOR).mergeByStation()
            if (found.isNotEmpty()) {
                candidates = found.take(config.maxCandidates)
                usedRadius = radius
                break
            }
        }
        if (candidates.isEmpty()) return RecommendationResult.NoCandidates(center, radii)

        val shortlist = Fairness.evaluate(candidates, input.startPoints, config.alpha)
            .sortedWith(Fairness.order)
            .take(config.shortlistSize)

        val keywords = pickKeywords(input.keywords)
        val food: List<List<FoodSearchResult>>? =
            if (keywords.isEmpty()) shortlist.map { emptyList() } else searchFood(shortlist, keywords)
        val foodAvailable = food != null

        val scored = shortlist.mapIndexed { i, entry ->
            val results = food?.get(i).orEmpty()
            val counts = keywords.indices.filter { it < results.size }.associate { k ->
                keywords[k].keyword to minOf(results[k].totalCount, config.foodCountCap)
            }
            val g = foodScore(keywords, counts)
            val restaurants = restaurantsInOrder(keywords, results, entry.station.location)
            Scored(entry, counts, restaurants, g, config.fairnessWeight * entry.fairness + config.foodWeight * g)
        }

        val ranked = scored
            .sortedWith(
                compareByDescending<Scored> { Score.key(it.score) }
                    .thenByDescending { Score.key(it.food) }
                    .thenBy { Score.key(it.entry.maxDistanceM) }
                    .thenBy { it.entry.station.name },
            )
            .take(config.topN)
            .mapIndexed { index, s ->
                RecommendedStation(
                    rank = index + 1,
                    station = s.entry.station,
                    distancesM = s.entry.distancesM,
                    maxDistanceM = s.entry.maxDistanceM,
                    gapM = s.entry.gapM,
                    matchedCounts = s.counts,
                    matchedCount = s.counts.values.sum(),
                    restaurants = s.restaurants,
                    fairnessScore = s.entry.fairness,
                    foodScore = s.food,
                    score = s.score,
                )
            }

        return RecommendationResult.Success(center, usedRadius, foodAvailable, ranked)
    }

    private companion object {
        const val RAW_FETCH_FACTOR = 2
    }

    private class Scored(
        val entry: FairnessEntry,
        val counts: Map<String, Int>,
        val restaurants: List<Restaurant>,
        val food: Double,
        val score: Double,
    )

    /**
     * 식당 목록을 식당 하나씩 정렬한다. 그 식당을 고른 사람이 많은 키워드의 식당이 먼저이고, 같은 키워드
     * 가중치 안에서는 역에서 가까운 식당이 먼저다(위치를 모르면 뒤로, 그다음 키워드 이름순).
     * 같은 식당이 여러 키워드에 걸리면 가장 앞선 한 번만 쓴다.
     */
    private fun restaurantsInOrder(
        keywords: List<KeywordWeight>,
        results: List<FoodSearchResult>,
        origin: LatLng,
    ): List<Restaurant> =
        keywords.indices.filter { it < results.size }
            .flatMap { k -> results[k].restaurants.map { r -> Ranked(keywords[k], r, distanceM(r, origin)) } }
            .sortedWith(
                compareByDescending<Ranked> { it.keyword.weight }
                    .thenBy { it.distanceM }
                    .thenBy { it.keyword.keyword },
            )
            .map { it.restaurant }
            .distinct()

    private class Ranked(val keyword: KeywordWeight, val restaurant: Restaurant, val distanceM: Double)

    private fun distanceM(restaurant: Restaurant, origin: LatLng): Double =
        restaurant.location?.let { GeoMath.distanceM(origin, it) } ?: Double.MAX_VALUE

    /** 키워드를 합치고(공백 제거·중복 합산) 가중치 높은 순으로 keywordCap개만 쓴다. */
    private fun pickKeywords(raw: List<KeywordWeight>): List<KeywordWeight> =
        raw.map { it.copy(keyword = it.keyword.trim()) }
            .filter { it.keyword.isNotEmpty() && it.weight > 0 }
            .groupBy { it.keyword }
            .map { (k, v) -> KeywordWeight(k, v.sumOf { it.weight }) }
            .sortedWith(compareByDescending<KeywordWeight> { it.weight }.thenBy { it.keyword })
            .take(config.keywordCap)

    /**
     * 키워드별 `ln(1+n) / ln(1+cap)`(0~1)의 가중 평균. 키워드가 없으면 0.
     * 식당이 충분히 많으면 더 늘어도 차이가 작고(54곳 vs 124곳), 적을 때의 차이(7곳 vs 19곳)는 크게 반영해
     * 번화가 쏠림을 줄인다. 일치 수 0이면 0, 상한이면 1이다.
     */
    private fun foodScore(keywords: List<KeywordWeight>, counts: Map<String, Int>): Double {
        val totalWeight = keywords.sumOf { it.weight }
        if (totalWeight == 0) return 0.0
        val scale = ln(1.0 + config.foodCountCap)
        val got = keywords.sumOf { ln(1.0 + (counts[it.keyword] ?: 0)) / scale * it.weight }
        return got / totalWeight
    }

    /** 역마다 키워드별 음식점을 동시에 검색한다. 하나라도 실패하면 null(공평성 순위로 대체). */
    private suspend fun searchFood(
        shortlist: List<FairnessEntry>,
        keywords: List<KeywordWeight>,
    ): List<List<FoodSearchResult>>? = try {
        val gate = Semaphore(config.maxConcurrentRequests)
        coroutineScope {
            shortlist.map { entry ->
                keywords.map { kw ->
                    async {
                        gate.withPermit { places.searchRestaurants(entry.station.location, config.foodRadiusM, kw.keyword) }
                    }
                }
            }.map { it.awaitAll() }
        }
    } catch (e: PlaceSearchException) {
        null
    }
}
