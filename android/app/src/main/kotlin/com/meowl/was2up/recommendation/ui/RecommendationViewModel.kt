package com.meowl.was2up.recommendation.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.meowl.was2up.appointment.data.AppointmentDetail
import com.meowl.was2up.appointment.data.ConfirmedRestaurant
import com.meowl.was2up.appointment.domain.MeetingPlace
import com.meowl.was2up.appointment.data.SavedRecommendation
import com.meowl.was2up.common.network.AppError
import com.meowl.was2up.common.network.toAppError
import com.meowl.was2up.navigation.RecommendationRoute
import com.meowl.was2up.recommendation.domain.RecommendationGateway
import com.meowl.was2up.recommendation.domain.RunRecommendationResult
import com.meowl.was2up.recommendation.domain.RunRecommendationUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface RecommendationUiState {
    data object Loading : RecommendationUiState

    /** 저장된 추천 결과. [foodInfoAvailable]이 false면 음식점 정보 없이 공평성만으로 정한 순위다(5.4). */
    data class Result(
        val title: String,
        val stations: List<SavedRecommendation>,
        val foodInfoAvailable: Boolean = true,
        /** 주선자만 약속 장소를 정할 수 있다. */
        val isHost: Boolean = false,
        /** 주선자가 정한 약속 장소(역 이름). 정하기 전에는 null이다. */
        val confirmedStation: String? = null,
        val isConfirming: Boolean = false,
        /** 장소를 정하거나 해제하다 실패했을 때 화면 아래에 알린다. */
        val placeError: AppError? = null,
        /** 주선자가 지도에서 고른 약속 식당. 고르기 전에는 null이다. */
        val confirmedRestaurant: MeetingPlace? = null,
        /** 지금 지도 위 카드에 보이는 가게(음식점 목록·핀·지도의 아무 가게). 닫으면 null이다. */
        val pickedPlace: MeetingPlace? = null,
        /** 지도에서 누른 가게의 분류·주소를 찾는 중. 이름과 위치는 이미 카드에 보인다. */
        val isLookingUp: Boolean = false,
        /** 참여자 출발지(지도에 찍는다). 집 주소는 담지 않는다. */
        val starts: List<ParticipantStart> = emptyList(),
    ) : RecommendationUiState

    /**
 * 지도에 찍는 참여자 출발지. 직접 정한 출발지는 정확한 위치이고, 정하지 않은 참여자는 서버가 집 근처(약 1km)로
 * 뭉갠 위치([approximate])다. 집 주소 자체는 어디에도 나오지 않는다.
 */
data class ParticipantStart(val nickname: String?, val lat: Double, val lng: Double, val approximate: Boolean)

/** 출발지가 정해진 참여자가 2명 미만이라 계산할 수 없다(FR-R-01). */
    data class NotEnoughStartPoints(val missingNicknames: List<String?>) : RecommendationUiState

    /** 반경 10km까지 넓혀도 후보 역이 없다. */
    data object NoCandidates : RecommendationUiState

    data class Failed(val error: AppError) : RecommendationUiState
}

/**
 * SCR-07 추천 결과(FR-R-01, FR-R-06). 저장된 결과가 있으면 그대로 보이고, 없으면 계산해서 저장한 뒤 보인다.
 * "다시 추천받기"는 [rerun]으로 계산해 기존 결과를 덮어쓴다. 지도·식당 목록 화면(Y6)은 이 상태를 그대로 쓰면 된다.
 */
@HiltViewModel
class RecommendationViewModel internal constructor(
    private val appointmentId: Long,
    private val gateway: RecommendationGateway,
    private val runRecommendation: RunRecommendationUseCase,
) : ViewModel() {

    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        gateway: RecommendationGateway,
        runRecommendation: RunRecommendationUseCase,
    ) : this(savedStateHandle.toRoute<RecommendationRoute>().appointmentId, gateway, runRecommendation)

    private val _uiState = MutableStateFlow<RecommendationUiState>(RecommendationUiState.Loading)
    val uiState: StateFlow<RecommendationUiState> = _uiState.asStateFlow()

    private var running = false

    init {
        load()
    }

    /** 저장된 결과를 불러오고, 없으면 새로 계산한다. */
    fun load() = launchOnce {
        val saved = try {
            gateway.appointment(appointmentId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _uiState.value = RecommendationUiState.Failed(e.toAppError())
            return@launchOnce
        }
        if (saved.recommendations.isNotEmpty()) {
            _uiState.value = result(saved)
        } else {
            compute()
        }
    }

    /** 참여자가 출발지·키워드를 바꾼 뒤 다시 계산한다. */
    fun rerun() = launchOnce { compute() }

    private suspend fun compute() {
        _uiState.value = RecommendationUiState.Loading
        _uiState.value = when (val result = runRecommendation(appointmentId)) {
            is RunRecommendationResult.Saved -> result(result.appointment, foodInfoAvailable = result.result.foodInfoAvailable)
            is RunRecommendationResult.NotEnoughStartPoints -> RecommendationUiState.NotEnoughStartPoints(result.missingNicknames)
            is RunRecommendationResult.NoCandidates -> RecommendationUiState.NoCandidates
            is RunRecommendationResult.Failed -> RecommendationUiState.Failed(result.error)
        }
    }

    private suspend fun result(detail: AppointmentDetail, foodInfoAvailable: Boolean = true): RecommendationUiState.Result =
        RecommendationUiState.Result(
            title = detail.title,
            stations = detail.recommendations.sortedBy { it.rank },
            foodInfoAvailable = foodInfoAvailable,
            isHost = isHost(detail),
            confirmedStation = detail.confirmedStation?.stationName,
            confirmedRestaurant = detail.confirmedRestaurant?.toPlace(),
            starts = detail.participants.mapNotNull { member ->
                member.start?.let { RecommendationUiState.ParticipantStart(member.nickname, it.lat, it.lng, approximate = it.fromHome) }
            },
        )

    /** 내 정보를 못 읽어도 결과는 보여 준다. 이 경우 주선자 기능(장소 정하기)만 숨는다. */
    private suspend fun isHost(detail: AppointmentDetail): Boolean = try {
        gateway.me().userId == detail.hostId
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }

    /** 주선자가 [rank]위 역을 약속 장소로 정한다(FR-A-03). 실패하면 이전 상태를 그대로 두고 오류만 알린다. */
    fun confirmPlace(rank: Int) = changePlace { gateway.confirmPlace(appointmentId, rank) }

    /** 정한 약속 장소를 해제한다. */
    fun clearPlace() = changePlace { gateway.clearPlace(appointmentId) }

    /** 주선자가 [place]를 약속 식당으로 정한다. 추천 결과에 없는 가게도 된다. */
    fun confirmRestaurant(place: MeetingPlace) = changePlace { gateway.confirmRestaurant(appointmentId, place) }

    /** 정한 약속 식당을 해제한다. */
    fun clearRestaurant() = changePlace { gateway.clearRestaurant(appointmentId) }

    /** 음식점 목록이나 핀에서 고른 가게를 카드에 보인다. */
    fun pickPlace(place: MeetingPlace) {
        lookupJob?.cancel()
        update { it.copy(pickedPlace = place, isLookingUp = false) }
    }

    /**
     * 지도에서 아무 가게나 눌렀다. 지도가 준 장소 ID와 이름으로 카드를 바로 띄우고, 분류·주소는 찾는 대로 채운다.
     * 못 찾거나 오류가 나도 이름이 있으니 카드와 "여기서 만나기"는 그대로 쓸 수 있다.
     */
    fun pickPoi(poiId: String, name: String, lat: Double, lng: Double) {
        lookupJob?.cancel()
        val provisional = MeetingPlace(name, "", "", lat, lng, "$KAKAO_PLACE_URL$poiId")
        update { it.copy(pickedPlace = provisional, isLookingUp = true) }
        lookupJob = viewModelScope.launch {
            val found = try {
                gateway.lookupPlace(poiId, lat, lng)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            // 찾는 사이 다른 가게를 눌렀으면 버린다.
            update { state ->
                if (state.pickedPlace != provisional) state
                else state.copy(
                    pickedPlace = found?.copy(name = name, placeUrl = found.placeUrl.ifBlank { provisional.placeUrl }) ?: provisional,
                    isLookingUp = false,
                )
            }
        }
    }

    fun dismissPlace() {
        lookupJob?.cancel()
        update { it.copy(pickedPlace = null, isLookingUp = false) }
    }

    private var lookupJob: Job? = null

    private fun update(change: (RecommendationUiState.Result) -> RecommendationUiState.Result) {
        (_uiState.value as? RecommendationUiState.Result)?.let { _uiState.value = change(it) }
    }

    fun dismissPlaceError() {
        (_uiState.value as? RecommendationUiState.Result)?.let { _uiState.value = it.copy(placeError = null) }
    }

    private fun changePlace(request: suspend () -> AppointmentDetail) {
        val current = _uiState.value as? RecommendationUiState.Result ?: return
        if (current.isConfirming || !current.isHost) return
        _uiState.value = current.copy(isConfirming = true, placeError = null)
        viewModelScope.launch {
            val next = try {
                val detail = request()
                current.copy(
                    confirmedStation = detail.confirmedStation?.stationName,
                    confirmedRestaurant = detail.confirmedRestaurant?.toPlace(),
                    isConfirming = false,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                current.copy(isConfirming = false, placeError = e.toAppError())
            }
            _uiState.value = next
        }
    }

    /** 이미 계산 중이면 중복 실행하지 않는다(버튼 연타 방지). */
    private fun launchOnce(block: suspend () -> Unit) {
        if (running) return
        running = true
        viewModelScope.launch {
            try {
                block()
            } finally {
                running = false
            }
        }
    }
}

private const val KAKAO_PLACE_URL = "https://place.map.kakao.com/"

private fun ConfirmedRestaurant.toPlace() = MeetingPlace(name, category, address, lat, lng, placeUrl)
