package com.meowl.was2up.recommendation.ui

import com.meowl.was2up.appointment.data.AppointmentDetail
import com.meowl.was2up.appointment.data.AppointmentPhase
import com.meowl.was2up.appointment.data.ConfirmedStation
import com.meowl.was2up.appointment.data.Participant
import com.meowl.was2up.appointment.data.SaveRecommendationsRequest
import com.meowl.was2up.appointment.data.SavedRecommendation
import com.meowl.was2up.appointment.data.StartPoint
import com.meowl.was2up.common.network.AppError
import com.meowl.was2up.recommendation.FoodSearchResult
import com.meowl.was2up.recommendation.LatLng
import com.meowl.was2up.recommendation.PlaceSearchClient
import com.meowl.was2up.recommendation.Recommender
import com.meowl.was2up.recommendation.Station
import com.meowl.was2up.recommendation.domain.MyProfile
import com.meowl.was2up.recommendation.domain.RecommendationGateway
import com.meowl.was2up.recommendation.domain.RunRecommendationUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class RecommendationViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val at = Instant.parse("2026-12-20T09:00:00Z")
    private val mid = Station("가운데역", LatLng(37.5, 127.0))

    private fun saved(rank: Int, name: String) =
        SavedRecommendation(rank, name, 37.5, 127.0, 1000.0, 200.0, 2, 0.8, emptyList(), at)

    private fun appointment(starts: Int = 2, recs: List<SavedRecommendation> = emptyList()) = AppointmentDetail(
        id = 1, title = "저녁", startsAt = at, status = AppointmentPhase.UPCOMING, hostId = 1,
        participants = (1..starts).map {
            Participant(it.toLong(), "사람$it", start = StartPoint(null, null, 37.5, 126.9 + it * 0.1), keywords = listOf("초밥"))
        } + if (starts == 1) listOf(Participant(9, "미입력")) else emptyList(),
        recommendations = recs,
    )

    private class Gateway(var current: AppointmentDetail, val loadError: Throwable? = null) : RecommendationGateway {
        var saves = 0

        override suspend fun appointment(id: Long): AppointmentDetail = loadError?.let { throw it } ?: current

        override suspend fun me() = MyProfile(1, null)

        override suspend fun save(id: Long, request: SaveRecommendationsRequest): AppointmentDetail {
            saves++
            current = current.copy(
                recommendations = request.items.map {
                    SavedRecommendation(it.rank, it.stationName, it.stationLat, it.stationLng, it.maxDistanceM, it.gapM, it.matchedCount, it.score, emptyList(), Instant.EPOCH)
                },
            )
            return current
        }

        var confirmError: Throwable? = null

        override suspend fun confirmPlace(id: Long, rank: Int): AppointmentDetail {
            confirmError?.let { throw it }
            val station = current.recommendations.first { it.rank == rank }
            current = current.copy(confirmedStation = ConfirmedStation(station.stationName, station.stationLat, station.stationLng))
            return current
        }

        override suspend fun clearPlace(id: Long): AppointmentDetail {
            current = current.copy(confirmedStation = null)
            return current
        }
    }

    private val places = object : PlaceSearchClient {
        override suspend fun searchStations(center: LatLng, radiusM: Int, limit: Int) = listOf(mid)

        override suspend fun searchRestaurants(center: LatLng, radiusM: Int, keyword: String) = FoodSearchResult(0, emptyList())
    }

    private fun vm(gateway: Gateway) =
        RecommendationViewModel(1, gateway, RunRecommendationUseCase(gateway, Recommender(places)))

    @Test
    fun `저장된 추천이 있으면 다시 계산하지 않고 그대로 보인다`() {
        val gateway = Gateway(appointment(recs = listOf(saved(2, "둘째역"), saved(1, "첫째역"))))
        val state = vm(gateway).uiState.value as RecommendationUiState.Result

        assertEquals(listOf("첫째역", "둘째역"), state.stations.map { it.stationName })
        assertEquals(0, gateway.saves)
    }

    @Test
    fun `저장된 추천이 없으면 계산해서 저장하고 보인다`() {
        val gateway = Gateway(appointment())
        val state = vm(gateway).uiState.value as RecommendationUiState.Result

        assertEquals("가운데역", state.stations.first().stationName)
        assertEquals(1, gateway.saves)
    }

    @Test
    fun `출발지를 아는 참여자가 모자라면 안내와 미입력자를 보인다`() {
        val state = vm(Gateway(appointment(starts = 1))).uiState.value
        assertEquals(listOf<String?>("미입력"), (state as RecommendationUiState.NotEnoughStartPoints).missingNicknames)
    }

    @Test
    fun `불러오기가 실패하면 오류 상태이고 다시 시도하면 성공한다`() {
        val gateway = Gateway(appointment(recs = listOf(saved(1, "첫째역"))), loadError = IOException("offline"))
        val viewModel = vm(gateway)
        assertEquals(AppError.Kind.NETWORK, (viewModel.uiState.value as RecommendationUiState.Failed).error.kind)
    }

    @Test
    fun `주선자는 역을 약속 장소로 정하고 해제할 수 있다`() {
        val gateway = Gateway(appointment(recs = listOf(saved(1, "첫째역"), saved(2, "둘째역"))))
        val viewModel = vm(gateway)
        assertTrue((viewModel.uiState.value as RecommendationUiState.Result).isHost)

        viewModel.confirmPlace(2)
        assertEquals("둘째역", (viewModel.uiState.value as RecommendationUiState.Result).confirmedStation)

        viewModel.clearPlace()
        assertEquals(null, (viewModel.uiState.value as RecommendationUiState.Result).confirmedStation)
    }

    @Test
    fun `이미 정해진 장소가 있으면 결과에 그대로 보인다`() {
        val detail = appointment(recs = listOf(saved(1, "첫째역"))).copy(confirmedStation = ConfirmedStation("첫째역", 37.5, 127.0))
        val state = vm(Gateway(detail)).uiState.value as RecommendationUiState.Result
        assertEquals("첫째역", state.confirmedStation)
    }

    @Test
    fun `주선자가 아니면 장소를 정할 수 없다`() {
        val gateway = Gateway(appointment(recs = listOf(saved(1, "첫째역"))).copy(hostId = 99))
        val viewModel = vm(gateway)

        viewModel.confirmPlace(1)

        val state = viewModel.uiState.value as RecommendationUiState.Result
        assertTrue(!state.isHost)
        assertEquals(null, state.confirmedStation)
    }

    @Test
    fun `장소 정하기가 실패하면 이전 상태를 두고 오류를 알린다`() {
        val gateway = Gateway(appointment(recs = listOf(saved(1, "첫째역")))).apply { confirmError = IOException("offline") }
        val viewModel = vm(gateway)

        viewModel.confirmPlace(1)

        val state = viewModel.uiState.value as RecommendationUiState.Result
        assertEquals(null, state.confirmedStation)
        assertEquals(AppError.Kind.NETWORK, state.placeError?.kind)

        viewModel.dismissPlaceError()
        assertEquals(null, (viewModel.uiState.value as RecommendationUiState.Result).placeError)
    }

    @Test
    fun `다시 추천받기는 결과를 덮어쓴다`() {
        val gateway = Gateway(appointment(recs = listOf(saved(1, "옛역"))))
        val viewModel = vm(gateway)
        viewModel.rerun()

        val state = viewModel.uiState.value as RecommendationUiState.Result
        assertEquals("가운데역", state.stations.single().stationName)
        assertEquals(1, gateway.saves)
        assertTrue(state.foodInfoAvailable)
    }
}
