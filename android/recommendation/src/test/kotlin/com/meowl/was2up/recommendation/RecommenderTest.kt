package com.meowl.was2up.recommendation

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class RecommenderTest {
    // 서울 위도(37.5) 선상에서 좌우 대칭인 두 출발지. 중심점은 (37.5, 127.0).
    private val west = LatLng(37.5, 126.90)
    private val east = LatLng(37.5, 127.10)
    private val starts = listOf(west, east)

    private val mid = Station("가운데역", LatLng(37.5, 127.00))
    private val nearWest = Station("서쪽역", LatLng(37.5, 126.97))
    private val nearEast = Station("동쪽역", LatLng(37.5, 127.03))
    private val far = Station("먼역", LatLng(37.53, 127.00))
    private val stations = mapOf(3_000 to listOf(far, nearEast, mid, nearWest))

    private fun recommend(
        client: PlaceSearchClient,
        input: RecommendationInput,
        config: RecommendationConfig = RecommendationConfig(),
    ): RecommendationResult = runBlocking { Recommender(client, config).recommend(input) }

    private fun success(r: RecommendationResult) = assertIs<RecommendationResult.Success>(r)

    // SRS 5.4 (1) 좌우 대칭 두 출발지에서 중간 역이 1위
    @Test
    fun 좌우_대칭_두_출발지에서_중간역이_1위다() {
        val r = success(recommend(FakePlaceSearchClient(stations), RecommendationInput(starts)))
        assertEquals("가운데역", r.stations.first().station.name)
        assertEquals(1, r.stations.first().rank)
        assertEquals(0.0, r.stations.first().gapM, 1.0)
    }

    // SRS 5.4 (2) 키워드가 없으면 순위가 공평성 순과 같다
    @Test
    fun 키워드가_없으면_공평성_순으로만_정렬한다() {
        val client = FakePlaceSearchClient(stations)
        val r = success(recommend(client, RecommendationInput(starts, emptyList())))
        val expected = r.stations.sortedWith(
            compareByDescending<RecommendedStation> { Score.key(it.fairnessScore) }
                .thenBy { Score.key(it.maxDistanceM) }
                .thenBy { it.station.name },
        )
        assertEquals(expected.map { it.station }, r.stations.map { it.station })
        assertTrue(r.stations.all { it.foodScore == 0.0 })
        assertTrue(client.foodCalls.isEmpty(), "키워드가 없으면 음식점 검색을 하지 않는다")
        assertTrue(r.foodInfoAvailable)
    }

    // SRS 5.4 (3) 같은 입력을 반복해도 같은 출력
    @Test
    fun 같은_입력을_반복해도_같은_결과다() {
        val food = mapOf("서쪽역" to "초밥" to 4, "동쪽역" to "고기" to 9, "가운데역" to "초밥" to 2)
        val input = RecommendationInput(starts, listOf(KeywordWeight("초밥", 2), KeywordWeight("고기", 1)))
        val results = (1..5).map { recommend(FakePlaceSearchClient(stations, food), input) }
        assertTrue(results.all { it == results.first() })
    }

    // SRS 5.4 (4) 후보 0개면 반경을 넓혀 다시 찾고, 그래도 없으면 실패 결과
    @Test
    fun 후보가_없으면_반경을_넓혀_다시_찾고_끝내_없으면_NoCandidates를_돌려준다() {
        val client = FakePlaceSearchClient(emptyMap())
        val r = recommend(client, RecommendationInput(starts))
        val failure = assertIs<RecommendationResult.NoCandidates>(r)
        assertEquals(listOf(3_000, 5_000, 10_000), client.stationRadiiCalled.toList())
        assertEquals(listOf(3_000, 5_000, 10_000), failure.searchedRadiiM)
    }

    @Test
    fun 넓힌_반경에서_후보를_찾으면_그_반경으로_계속한다() {
        val client = FakePlaceSearchClient(mapOf(5_000 to listOf(mid)))
        val r = success(recommend(client, RecommendationInput(starts)))
        assertEquals(5_000, r.searchRadiusM)
        assertEquals(listOf(3_000, 5_000), client.stationRadiiCalled.toList())
    }

    @Test
    fun 음식_일치가_많으면_공평성이_조금_낮은_역이_앞선다() {
        val food = mapOf("동쪽역" to "초밥" to RecommendationConfig().foodCountCap, "가운데역" to "초밥" to 0)
        val input = RecommendationInput(starts, listOf(KeywordWeight("초밥", 2)))
        val r = success(recommend(FakePlaceSearchClient(stations, food), input))
        val byName = r.stations.associateBy { it.station.name }
        assertEquals(RecommendationConfig().foodCountCap, byName.getValue("동쪽역").matchedCounts["초밥"])
        assertTrue(byName.getValue("동쪽역").score > byName.getValue("서쪽역").score)
        assertTrue(byName.getValue("동쪽역").foodScore > byName.getValue("가운데역").foodScore)
    }

    @Test
    fun 음식_점수는_로그_스케일이라_적을_때의_차이가_많을_때의_차이보다_크다() {
        fun score(n: Int): Double {
            val client = FakePlaceSearchClient(mapOf(3_000 to listOf(mid)), mapOf("가운데역" to "초밥" to n))
            return success(recommend(client, RecommendationInput(starts, listOf(KeywordWeight("초밥", 1))))).stations.single().foodScore
        }
        assertEquals(0.0, score(0), 1e-9)
        assertTrue(score(19) - score(7) > score(124) - score(54), "7→19곳 차이가 54→124곳 차이보다 커야 한다")
        assertTrue(score(7) < score(19) && score(19) < score(54) && score(54) < score(124))
        assertEquals(1.0, score(RecommendationConfig().foodCountCap), 1e-9)
    }

    @Test
    fun 키워드_점수는_가중치로_평균한다() {
        val food = mapOf("가운데역" to "초밥" to 130, "가운데역" to "고기" to 0)
        val client = FakePlaceSearchClient(mapOf(3_000 to listOf(mid)), food)
        val r = success(recommend(client, RecommendationInput(starts, listOf(KeywordWeight("초밥", 3), KeywordWeight("고기", 1)))))
        assertEquals(0.75, r.stations.single().foodScore, 1e-9)
    }

    @Test
    fun 키워드_일치_수는_상한에서_자른다() {
        val cap = RecommendationConfig().foodCountCap
        val food = mapOf("가운데역" to "초밥" to cap + 40)
        val r = success(recommend(FakePlaceSearchClient(stations, food), RecommendationInput(starts, listOf(KeywordWeight("초밥", 1)))))
        val mid = r.stations.first { it.station.name == "가운데역" }
        assertEquals(cap, mid.matchedCounts["초밥"])
        assertEquals(1.0, mid.foodScore, 1e-9)
    }

    @Test
    fun 음식점_검색이_실패하면_공평성_순위로_대체하고_알린다() {
        val client = FakePlaceSearchClient(stations, failFood = true)
        val r = success(recommend(client, RecommendationInput(starts, listOf(KeywordWeight("초밥", 1)))))
        assertFalse(r.foodInfoAvailable)
        assertEquals("가운데역", r.stations.first().station.name)
        assertTrue(r.stations.all { it.foodScore == 0.0 })
    }

    @Test
    fun 후보가_1개면_순위도_1개다() {
        val r = success(recommend(FakePlaceSearchClient(mapOf(3_000 to listOf(mid))), RecommendationInput(starts)))
        assertEquals(1, r.stations.size)
    }

    @Test
    fun 모든_출발지가_같은_곳이어도_오류없이_계산된다() {
        val same = LatLng(37.5, 127.0)
        val r = success(recommend(FakePlaceSearchClient(stations), RecommendationInput(listOf(same, same, same))))
        assertEquals("가운데역", r.stations.first().station.name)
        assertTrue(r.stations.all { it.score.isFinite() })
    }

    @Test
    fun 음식점은_공평성_상위_shortlistSize개_역만_검색한다() {
        val many = (1..12).map { Station("역%02d".format(it), LatLng(37.5, 127.0 + it * 0.001)) }
        val client = FakePlaceSearchClient(mapOf(3_000 to many.take(12)))
        recommend(client, RecommendationInput(starts, listOf(KeywordWeight("초밥", 1), KeywordWeight("고기", 1))))
        assertEquals(8 * 2, client.foodCalls.size)
        assertEquals(8, client.foodCalls.map { it.first }.distinct().size)
    }

    @Test
    fun 키워드는_가중치_높은_순으로_keywordCap개만_쓴다() {
        val kws = (1..8).map { KeywordWeight("k$it", it) }
        val client = FakePlaceSearchClient(mapOf(3_000 to listOf(mid)))
        recommend(client, RecommendationInput(starts, kws))
        assertEquals(setOf("k8", "k7", "k6", "k5", "k4"), client.foodCalls.map { it.second }.toSet())
    }

    @Test
    fun 식당은_많이_고른_키워드_먼저_같으면_식당별로_가까운_순이다() {
        val food = mapOf(
            "가운데역" to "초밥" to 3, "가운데역" to "파스타" to 3, "가운데역" to "라멘" to 3,
        )
        val nearest = mapOf(
            "가운데역" to "초밥" to 300.0, "가운데역" to "파스타" to 65.0, "가운데역" to "라멘" to 60.0,
        )
        val client = FakePlaceSearchClient(mapOf(3_000 to listOf(mid)), food, nearestRestaurantM = nearest)
        val input = RecommendationInput(starts, listOf(KeywordWeight("초밥", 3), KeywordWeight("파스타", 2), KeywordWeight("라멘", 2)))
        val names = success(recommend(client, input)).stations.single().restaurants.map { it.name.substringAfter("-") }
        // 초밥(3명)이 먼저. 파스타·라멘은 2명으로 같아서 키워드 묶음 없이 식당별 거리순(라멘 60, 파스타 65, 라멘 70...)으로 섞인다.
        assertEquals(
            listOf("초밥-0", "초밥-1", "초밥-2", "라멘-0", "파스타-0", "라멘-1", "파스타-1", "라멘-2", "파스타-2"),
            names,
        )
    }

    @Test
    fun 키워드_동점이고_거리도_같거나_모르면_이름순이다() {
        val food = mapOf("가운데역" to "파스타" to 1, "가운데역" to "라멘" to 1)
        val client = FakePlaceSearchClient(mapOf(3_000 to listOf(mid)), food)
        val input = RecommendationInput(starts, listOf(KeywordWeight("파스타", 2), KeywordWeight("라멘", 2)))
        val names = success(recommend(client, input)).stations.single().restaurants.map { it.name }
        assertEquals(listOf("가운데역-라멘-0", "가운데역-파스타-0"), names)
    }

    @Test
    fun 노선별로_나뉜_같은_역은_하나의_후보로_합친다() {
        val line2 = Station("가운데역 2호선", LatLng(37.5, 127.0001))
        val shinbundang = Station("가운데역 신분당선", LatLng(37.5, 127.0002))
        val other = Station("서쪽역 9호선", LatLng(37.5, 126.97))
        val client = FakePlaceSearchClient(mapOf(3_000 to listOf(line2, shinbundang, other)))
        val r = success(recommend(client, RecommendationInput(starts, listOf(KeywordWeight("초밥", 1)))))
        assertEquals(listOf("가운데역", "서쪽역").sorted(), r.stations.map { it.station.name }.sorted())
        assertEquals(listOf("2호선", "신분당선"), r.stations.first { it.station.name == "가운데역" }.station.lines)
        assertEquals(2, client.foodCalls.size, "합친 역마다 한 번씩만 음식점을 검색한다")
    }

    @Test
    fun 역_이름에서_노선을_분리한다() {
        assertEquals("강남역" to "2호선", splitStationName("강남역 2호선"))
        assertEquals("서울역" to "GTX-A", splitStationName("서울역 GTX-A"))
        assertEquals("역삼역" to "2호선", splitStationName("역삼역 2호선"))
        assertEquals("서울역" to null, splitStationName("서울역"))
        assertEquals("남한산성입구(성남법원, 검찰청)역" to "8호선", splitStationName("남한산성입구(성남법원, 검찰청)역 8호선"))
        assertEquals("판교" to null, splitStationName("판교"))
    }

    @Test
    fun 출발지가_2개_미만이면_거부한다() {
        assertFailsWith<IllegalArgumentException> {
            recommend(FakePlaceSearchClient(stations), RecommendationInput(listOf(west)))
        }
    }

    @Test
    fun 참여자별_키워드를_합쳐_가중치를_계산한다() {
        val w = KeywordWeight.fromParticipants(listOf(listOf("초밥", "고기"), listOf("초밥 ", "초밥"), listOf("")))
        assertEquals(listOf(KeywordWeight("초밥", 2), KeywordWeight("고기", 1)), w)
    }

    @Test
    fun 거리는_출발지_순서대로_돌려준다() {
        val r = success(recommend(FakePlaceSearchClient(stations), RecommendationInput(starts)))
        val s = r.stations.first { it.station.name == "서쪽역" }
        assertTrue(s.distancesM[0] < s.distancesM[1])
        assertNotEquals(s.distancesM[0], s.distancesM[1])
        assertEquals(s.distancesM.max(), s.maxDistanceM)
    }
}
