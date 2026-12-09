package com.meowl.was2up.recommendation.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.meowl.was2up.appointment.data.SavedRecommendation
import com.meowl.was2up.common.network.AppError
import com.meowl.was2up.common.network.toAppError
import com.meowl.was2up.navigation.RecommendationRoute
import com.meowl.was2up.recommendation.domain.RecommendationGateway
import com.meowl.was2up.recommendation.domain.RunRecommendationResult
import com.meowl.was2up.recommendation.domain.RunRecommendationUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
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
    ) : RecommendationUiState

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
            _uiState.value = RecommendationUiState.Result(saved.title, saved.recommendations.sortedBy { it.rank })
        } else {
            compute()
        }
    }

    /** 참여자가 출발지·키워드를 바꾼 뒤 다시 계산한다. */
    fun rerun() = launchOnce { compute() }

    private suspend fun compute() {
        _uiState.value = RecommendationUiState.Loading
        _uiState.value = when (val result = runRecommendation(appointmentId)) {
            is RunRecommendationResult.Saved -> RecommendationUiState.Result(
                title = result.appointment.title,
                stations = result.appointment.recommendations.sortedBy { it.rank },
                foodInfoAvailable = result.result.foodInfoAvailable,
            )
            is RunRecommendationResult.NotEnoughStartPoints -> RecommendationUiState.NotEnoughStartPoints(result.missingNicknames)
            is RunRecommendationResult.NoCandidates -> RecommendationUiState.NoCandidates
            is RunRecommendationResult.Failed -> RecommendationUiState.Failed(result.error)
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
