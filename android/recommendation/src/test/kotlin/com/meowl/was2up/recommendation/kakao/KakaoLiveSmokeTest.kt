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
}
