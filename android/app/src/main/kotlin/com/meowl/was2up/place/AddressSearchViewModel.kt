package com.meowl.was2up.place

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meowl.was2up.common.network.toAppError
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.common.ui.toErrorState
import com.meowl.was2up.recommendation.kakao.AddressSearchClient
import com.meowl.was2up.recommendation.kakao.PlaceResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 검색어를 이 길이 이상 입력해야 검색한다. 한 글자 검색은 결과가 넓고 카카오 호출만 늘어난다. */
const val MIN_QUERY_LENGTH = 2

/** 입력을 멈추고 이만큼 지나면 검색한다(카카오 호출 수를 줄인다). */
const val SEARCH_DEBOUNCE_MS = 300L

data class AddressSearchUiState(
    val query: String = "",
    /** 아직 검색하지 않았으면 null(검색어가 짧음). */
    val results: UiState<List<PlaceResult>>? = null,
)

/**
 * 집 주소(SCR-01)와 약속별 출발지(SCR-06)가 함께 쓰는 주소·장소명 검색(FR-U-02, FR-A-08).
 * 주소든 장소명이든 하나의 검색어로 찾는다. 카카오 호출 실패는 화면 오류 상태로 보여 준다(NFR-06).
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class AddressSearchViewModel @Inject constructor(
    private val client: AddressSearchClient,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddressSearchUiState())
    val uiState: StateFlow<AddressSearchUiState> = _uiState.asStateFlow()

    private val queries = MutableStateFlow("")

    init {
        viewModelScope.launch {
            queries
                .debounce(SEARCH_DEBOUNCE_MS)
                .distinctUntilChanged()
                .collectLatest { search(it.trim()) }
        }
    }

    fun onQueryChange(value: String) {
        _uiState.update { it.copy(query = value) }
        queries.value = value
        // 검색어를 고치기 시작하면 이전 결과는 낡았으니 지운다.
        if (value.trim().length < MIN_QUERY_LENGTH) _uiState.update { it.copy(results = null) }
    }

    /** 오류 화면의 "다시 시도". */
    fun retry() {
        val query = _uiState.value.query.trim()
        viewModelScope.launch { search(query) }
    }

    private suspend fun search(query: String) {
        if (query.length < MIN_QUERY_LENGTH) {
            _uiState.update { it.copy(results = null) }
            return
        }
        _uiState.update { it.copy(results = UiState.Loading) }
        val results = try {
            val found = client.search(query)
            if (found.isEmpty()) UiState.Empty else UiState.Success(found)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.toAppError().toErrorState()
        }
        _uiState.update { it.copy(results = results) }
    }
}
