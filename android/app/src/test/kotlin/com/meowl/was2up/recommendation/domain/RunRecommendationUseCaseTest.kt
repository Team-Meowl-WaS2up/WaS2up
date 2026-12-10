package com.meowl.was2up.recommendation.domain

import com.meowl.was2up.appointment.data.AppointmentDetail
import com.meowl.was2up.appointment.data.AppointmentPhase
import com.meowl.was2up.appointment.domain.MeetingPlace
import com.meowl.was2up.appointment.data.Participant
import com.meowl.was2up.appointment.data.SaveRecommendationsRequest
import com.meowl.was2up.appointment.data.StartPoint
import com.meowl.was2up.common.network.AppError
import com.meowl.was2up.recommendation.FoodSearchResult
import com.meowl.was2up.recommendation.LatLng
import com.meowl.was2up.recommendation.PlaceSearchClient
import com.meowl.was2up.recommendation.Recommender
import com.meowl.was2up.recommendation.Restaurant
import com.meowl.was2up.recommendation.Station
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Instant

class RunRecommendationUseCaseTest {
    private val west = LatLng(37.5, 126.90)
    private val east = LatLng(37.5, 127.10)
    private val mid = Station("가운데역", LatLng(37.5, 127.0))
    private val sideStation = Station("서쪽역", LatLng(37.5, 126.97))

    private fun participant(id: Long, name: String, start: LatLng?, vararg keywords: String) = Participant(
        userId = id,
        nickname = name,
        isHost = id == 1L,
        start = start?.let { StartPoint(label = "$name 출발", address = "주소", lat = it.lat, lng = it.lng) },
        keywords = keywords.toList(),
    )

    /** 서버가 출발지를 비운 참여자에게 집 근처 좌표를 채워 준 모습. */
    private fun homeFilled(id: Long, name: String, near: LatLng) = Participant(
        userId = id,
        nickname = name,
        isHost = id == 1L,
        start = StartPoint(label = null, address = null, lat = near.lat, lng = near.lng, fromHome = true),
    )

    private fun appointment(vararg participants: Participant) = AppointmentDetail(
        id = 10, title = "저녁", startsAt = Instant.parse("2026-12-20T09:00:00Z"),
        status = AppointmentPhase.UPCOMING, hostId = 1, participants = participants.toList(),
    )

    private class FakeGateway(
        private val appointment: AppointmentDetail,
        private val me: MyProfile,
        private val saveError: Throwable? = null,
    ) : RecommendationGateway {
        var saved: SaveRecommendationsRequest? = null

        override suspend fun appointment(id: Long) = appointment

        override suspend fun me() = me

        override suspend fun save(id: Long, request: SaveRecommendationsRequest): AppointmentDetail {
            saveError?.let { throw it }
            saved = request
            return appointment
        }

        override suspend fun confirmPlace(id: Long, rank: Int) = appointment

        override suspend fun clearPlace(id: Long) = appointment

        override suspend fun confirmRestaurant(id: Long, place: MeetingPlace) = appointment

        override suspend fun clearRestaurant(id: Long) = appointment

        override suspend fun lookupPlace(poiId: String, lat: Double, lng: Double): MeetingPlace? = null
    }

    private class FakePlaces(
        private val stations: List<Station>,
        private val restaurantsPerKeyword: Int = 0,
    ) : PlaceSearchClient {
        val foodKeywords = mutableListOf<String>()

        override suspend fun searchStations(center: LatLng, radiusM: Int, limit: Int) = stations

        override suspend fun searchRestaurants(center: LatLng, radiusM: Int, keyword: String): FoodSearchResult {
            foodKeywords += keyword
            val list = List(restaurantsPerKeyword) { Restaurant("$keyword-$it", "음식점 > $keyword", LatLng(37.5 + it * 0.001, 127.0), "서울 $keyword", "http://place.map.kakao.com/$it") }
            return FoodSearchResult(restaurantsPerKeyword, list)
        }
    }

    private fun run(gateway: RecommendationGateway, places: PlaceSearchClient) =
        runBlocking { RunRecommendationUseCase(gateway, Recommender(places)).invoke(10) }

    @Test
    fun `출발지가 있는 두 명이면 추천을 계산해 서버에 저장한다`() {
        val gateway = FakeGateway(
            appointment(participant(1, "은송", west, "초밥"), participant(2, "서영", east, "초밥", "고기")),
            MyProfile(1, null),
        )
        val result = run(gateway, FakePlaces(listOf(mid, sideStation)))

        val saved = result as RunRecommendationResult.Saved
        assertEquals("가운데역", saved.result.stations.first().station.name)
        assertEquals(listOf(1L, 2L), saved.starts.map { it.userId })
        assertEquals("가운데역", gateway.saved!!.items.first().stationName)
        assertEquals(listOf(1, 2), gateway.saved!!.items.map { it.rank })
    }

    @Test
    fun `모든 참여자의 키워드를 합쳐 가중치로 쓴다`() {
        val places = FakePlaces(listOf(mid))
        val gateway = FakeGateway(
            appointment(participant(1, "은송", west, "초밥"), participant(2, "서영", east, "초밥", "고기")),
            MyProfile(1, null),
        )
        run(gateway, places)
        assertEquals(setOf("초밥", "고기"), places.foodKeywords.toSet())
    }

    @Test
    fun `내 출발지가 비어 있으면 내 집 좌표를 쓴다`() {
        val gateway = FakeGateway(
            appointment(participant(1, "은송", null), participant(2, "서영", east)),
            MyProfile(1, west),
        )
        val saved = run(gateway, FakePlaces(listOf(mid))) as RunRecommendationResult.Saved
        assertTrue(saved.starts.first { it.userId == 1L }.fromHome)
        assertEquals(west, saved.starts.first { it.userId == 1L }.location)
    }

    @Test
    fun `서버가 채워 준 다른 참여자의 집 근처 좌표도 계산에 쓴다`() {
        val gateway = FakeGateway(
            appointment(participant(1, "은송", west), homeFilled(2, "서영", east)),
            MyProfile(1, null),
        )
        val saved = run(gateway, FakePlaces(listOf(mid))) as RunRecommendationResult.Saved

        val other = saved.starts.first { it.userId == 2L }
        assertEquals(east, other.location)
        assertTrue(other.fromHome)
    }

    @Test
    fun `내 출발지가 서버가 채운 집 근처 좌표면 정확한 내 집 좌표를 쓴다`() {
        val rounded = LatLng(37.5, 126.9)
        val exactHome = LatLng(37.50432, 126.90178)
        val gateway = FakeGateway(
            appointment(homeFilled(1, "은송", rounded), participant(2, "서영", east)),
            MyProfile(1, exactHome),
        )
        val saved = run(gateway, FakePlaces(listOf(mid))) as RunRecommendationResult.Saved

        assertEquals(exactHome, saved.starts.first { it.userId == 1L }.location)
    }

    @Test
    fun `음식점의 위치와 주소와 링크도 서버에 저장한다`() {
        val gateway = FakeGateway(
            appointment(participant(1, "은송", west, "초밥"), participant(2, "서영", east, "초밥")),
            MyProfile(1, null),
        )
        run(gateway, FakePlaces(listOf(mid), restaurantsPerKeyword = 2))

        val restaurant = gateway.saved!!.items.first().restaurants.first()
        assertEquals(37.5, restaurant.lat!!, 1e-9)
        assertEquals(127.0, restaurant.lng!!, 1e-9)
        assertEquals("서울 초밥", restaurant.address)
        assertTrue(restaurant.placeUrl.startsWith("http://place.map.kakao.com/"))
    }

    @Test
    fun `다른 참여자가 출발지를 안 넣었으면 계산에서 빼고 이름을 알려 준다`() {
        val places = FakePlaces(listOf(mid))
        val gateway = FakeGateway(
            appointment(participant(1, "은송", west), participant(2, "서영", null)),
            MyProfile(1, null),
        )
        val result = run(gateway, places)

        val notEnough = result as RunRecommendationResult.NotEnoughStartPoints
        assertEquals(1, notEnough.resolvedCount)
        assertEquals(listOf<String?>("서영"), notEnough.missingNicknames)
        assertNull(gateway.saved)
    }

    @Test
    fun `출발지가 정해진 사람이 둘 이상이면 한 명이 비어도 계산한다`() {
        val gateway = FakeGateway(
            appointment(participant(1, "은송", west), participant(2, "서영", east), participant(3, "예슬", null)),
            MyProfile(1, null),
        )
        val saved = run(gateway, FakePlaces(listOf(mid))) as RunRecommendationResult.Saved
        assertEquals(2, saved.starts.size)
    }

    @Test
    fun `후보 역이 없으면 저장하지 않고 NoCandidates를 돌려준다`() {
        val gateway = FakeGateway(
            appointment(participant(1, "은송", west), participant(2, "서영", east)),
            MyProfile(1, null),
        )
        val result = run(gateway, FakePlaces(emptyList()))
        assertEquals(RunRecommendationResult.NoCandidates(listOf(3_000, 5_000, 10_000)), result)
        assertNull(gateway.saved)
    }

    @Test
    fun `식당 목록은 서버 한도(30건)에 맞춰 잘라 보낸다`() {
        val gateway = FakeGateway(
            appointment(participant(1, "은송", west, "a", "b", "c", "d", "e"), participant(2, "서영", east)),
            MyProfile(1, null),
        )
        run(gateway, FakePlaces(listOf(mid), restaurantsPerKeyword = 15))
        assertEquals(30, gateway.saved!!.items.first().restaurants.size)
    }

    @Test
    fun `저장 실패는 앱이 종료되지 않고 Failed로 돌려준다`() {
        val gateway = FakeGateway(
            appointment(participant(1, "은송", west), participant(2, "서영", east)),
            MyProfile(1, null),
            saveError = IOException("offline"),
        )
        val result = run(gateway, FakePlaces(listOf(mid)))
        assertEquals(AppError.Kind.NETWORK, (result as RunRecommendationResult.Failed).error.kind)
    }

    @Test
    fun `카카오 검색이 실패해도 Failed로 돌려준다`() {
        val failing = object : PlaceSearchClient {
            override suspend fun searchStations(center: LatLng, radiusM: Int, limit: Int): List<Station> =
                throw com.meowl.was2up.recommendation.PlaceSearchException("kakao down")

            override suspend fun searchRestaurants(center: LatLng, radiusM: Int, keyword: String) = FoodSearchResult(0, emptyList())
        }
        val gateway = FakeGateway(
            appointment(participant(1, "은송", west), participant(2, "서영", east)),
            MyProfile(1, null),
        )
        assertTrue(run(gateway, failing) is RunRecommendationResult.Failed)
    }

    @Test
    fun `저장 요청의 점수와 이름은 서버 검증 범위로 맞춘다`() {
        val long = "가".repeat(150)
        val station = com.meowl.was2up.recommendation.RecommendedStation(
            rank = 1, station = Station(long, mid.location), distancesM = listOf(1.0, 2.0), maxDistanceM = 2.0, gapM = 1.0,
            matchedCounts = emptyMap(), matchedCount = 3, restaurants = listOf(Restaurant(" ", "x"), Restaurant("식당", "c")),
            fairnessScore = 1.0, foodScore = 1.0, score = 1.0000000000000002,
        )
        val item = listOf(station).toSaveItems().single()
        assertEquals(100, item.stationName.length)
        assertEquals(1.0, item.score, 0.0)
        assertEquals(listOf("식당"), item.restaurants.map { it.name })
    }

    @Test
    fun `카카오가 응답하지 않으면 30초 뒤 네트워크 오류로 끝난다`() = runTest {
        val hanging = object : PlaceSearchClient {
            override suspend fun searchStations(center: LatLng, radiusM: Int, limit: Int): List<Station> {
                delay(Long.MAX_VALUE)
                return emptyList()
            }

            override suspend fun searchRestaurants(center: LatLng, radiusM: Int, keyword: String) = FoodSearchResult(0, emptyList())
        }
        val gateway = FakeGateway(
            appointment(participant(1, "은송", west), participant(2, "서영", east)),
            MyProfile(1, null),
        )

        val result = RunRecommendationUseCase(gateway, Recommender(hanging)).invoke(10)

        assertEquals(AppError.Kind.NETWORK, (result as RunRecommendationResult.Failed).error.kind)
        assertNull(gateway.saved)
    }
}
