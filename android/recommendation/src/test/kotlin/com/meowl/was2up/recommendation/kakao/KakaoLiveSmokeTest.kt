package com.meowl.was2up.recommendation.kakao

import com.meowl.was2up.recommendation.KeywordWeight
import com.meowl.was2up.recommendation.LatLng
import com.meowl.was2up.recommendation.RecommendationInput
import com.meowl.was2up.recommendation.RecommendationResult
import com.meowl.was2up.recommendation.Recommender
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.io.File
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * 실제 카카오 서버를 부르는 확인용 테스트. REST 키가 없으면 건너뛴다(CI·다른 팀원 영향 없음).
 * 키는 환경 변수 KAKAO_REST_API_KEY 또는 android/local.properties의 KAKAO_REST_API_KEY에서 읽는다.
 */
class KakaoLiveSmokeTest {
    private val key: String? = System.getenv("KAKAO_REST_API_KEY")?.takeIf { it.isNotBlank() }
        ?: listOf(File("../local.properties"), File("local.properties")).firstOrNull { it.exists() }?.let { f ->
            Properties().apply { f.inputStream().use { load(it) } }.getProperty("KAKAO_REST_API_KEY")?.takeIf { it.isNotBlank() }
        }

    private fun client(): KakaoLocalClient {
        assumeTrue(key != null, "KAKAO_REST_API_KEY가 없어 실제 호출 테스트를 건너뜁니다")
        return KakaoLocalClient(key!!)
    }

    private val gangnam = LatLng(lat = 37.4979, lng = 127.0276)

    @Test
    fun 실제_역_검색() = runBlocking {
        val stations = client().searchStations(gangnam, 3_000, 15)
        println("역 ${stations.size}개: ${stations.take(5).map { it.name }}")
        assertTrue(stations.isNotEmpty())
        assertTrue(stations.all { it.location.lat in 37.0..38.0 && it.location.lng in 126.0..128.0 }, "위도·경도가 서울 범위여야 한다(x/y 뒤바뀜 점검)")
    }

    @Test
    fun 실제_식당_검색() = runBlocking {
        val r = client().searchRestaurants(gangnam, 500, "초밥")
        println("초밥 일치 ${r.totalCount}개, 예: ${r.restaurants.take(3)}")
        assertTrue(r.totalCount > 0)
    }

    @Test
    fun 실제_주소와_장소명_검색() = runBlocking {
        val byAddress = client().search("서울 강남구 테헤란로 152")
        val byPlace = client().search("강남역")
        println("주소 검색: ${byAddress.take(2)}\n장소 검색: ${byPlace.take(2)}")
        assertTrue(byAddress.isNotEmpty() && byPlace.isNotEmpty())
    }

    @Test
    fun 실제_추천_전체_흐름과_소요시간() = runBlocking {
        val input = RecommendationInput(
            startPoints = listOf(LatLng(37.5563, 126.9236), LatLng(37.5133, 127.1002), LatLng(37.4979, 127.0276)), // 홍대, 잠실, 강남
            keywords = KeywordWeight.fromParticipants(listOf(listOf("초밥", "고기"), listOf("초밥"), listOf("파스타"))),
        )
        val t0 = System.nanoTime()
        val result = Recommender(client()).recommend(input)
        val sec = (System.nanoTime() - t0) / 1e9
        val ok = assertIs<RecommendationResult.Success>(result)
        ok.stations.forEach { println("${it.rank}. ${it.station.name} 최장 ${it.maxDistanceM.toInt()}m 일치 ${it.matchedCounts} 점수 ${"%.3f".format(it.score)}") }
        println("소요 %.1f초 (NFR-02 기준 10초), 음식 정보 ${ok.foodInfoAvailable}".format(sec))
        assertTrue(ok.stations.isNotEmpty())
    }

    /** NFR-02: 참여자 5명(키워드 최대) 기준 10초 이내. 5곳이 서울 전역에 흩어진 가장 느린 경우로 잰다. */
    @Test
    fun 다섯_명_기준_소요시간() = runBlocking {
        val input = RecommendationInput(
            startPoints = listOf(
                LatLng(37.5563, 126.9236), // 홍대
                LatLng(37.5133, 127.1002), // 잠실
                LatLng(37.4979, 127.0276), // 강남
                LatLng(37.6584, 127.0617), // 노원
                LatLng(37.4813, 126.9527), // 서울대입구
            ),
            keywords = KeywordWeight.fromParticipants(
                listOf(
                    listOf("초밥", "고기", "파스타", "카페", "치킨"),
                    listOf("초밥", "국밥", "분식"),
                    listOf("고기", "파스타", "중식"),
                    listOf("치킨", "이자카야", "곱창"),
                    listOf("카페", "브런치", "고기"),
                ),
            ),
        )
        val c = client()
        repeat(3) { round ->
            val t0 = System.nanoTime()
            val ok = assertIs<RecommendationResult.Success>(Recommender(c).recommend(input))
            val sec = (System.nanoTime() - t0) / 1e9
            println("5명 ${round + 1}회차: %.1f초, 반경 ${ok.searchRadiusM}m, 음식 정보 ${ok.foodInfoAvailable}, 1위 ${ok.stations.first().station.name}".format(sec))
            assertTrue(sec < 10.0, "5명 기준 10초를 넘었다: %.1f초".format(sec))
        }
    }
}
