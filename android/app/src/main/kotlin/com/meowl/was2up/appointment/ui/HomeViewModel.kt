package com.meowl.was2up.appointment.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meowl.was2up.appointment.domain.AppointmentFilter
import com.meowl.was2up.appointment.domain.AppointmentRepository
import com.meowl.was2up.appointment.domain.AppointmentSummary
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.common.ui.toErrorState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val filter: AppointmentFilter = AppointmentFilter.UPCOMING,
    val appointments: UiState<List<AppointmentSummary>> = UiState.Loading,
)

/** SCR-02 홈: 내 약속 목록을 예정·지난 탭으로 나눠 보인다(FR-A-02). 걸러내기와 정렬은 서버가 한다. */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: AppointmentRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun selectFilter(filter: AppointmentFilter) {
        if (filter == _uiState.value.filter) return
        _uiState.update { it.copy(filter = filter) }
        load()
    }

    /** 현재 탭을 다시 불러온다. 앞선 요청은 취소해 늦게 온 응답이 다른 탭 목록을 덮지 않게 한다. */
    fun load() = fetch(showLoading = true)

    /** 다른 화면에서 돌아왔을 때. 보이던 목록을 그대로 둔 채 새로 불러와 깜빡이지 않게 한다. */
    fun refresh() = fetch(showLoading = _uiState.value.appointments is UiState.Error)

    private fun fetch(showLoading: Boolean) {
        val filter = _uiState.value.filter
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (showLoading) _uiState.update { it.copy(appointments = UiState.Loading) }
            val result = try {
                val appointments = repository.getAppointments(filter)
                if (appointments.isEmpty()) UiState.Empty else UiState.Success(appointments)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.toErrorState()
            }
            _uiState.update { it.copy(appointments = result) }
        }
    }
}
