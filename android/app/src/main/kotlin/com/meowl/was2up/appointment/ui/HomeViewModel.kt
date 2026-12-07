package com.meowl.was2up.appointment.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meowl.was2up.appointment.domain.Appointment
import com.meowl.was2up.appointment.domain.AppointmentRepository
import com.meowl.was2up.appointment.domain.phaseAt
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.common.ui.toErrorState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

enum class HomeTab { UPCOMING, PAST }

data class HomeUiState(
    val tab: HomeTab = HomeTab.UPCOMING,
    val appointments: UiState<List<AppointmentItem>> = UiState.Loading,
)

/** SCR-02 홈: 내 약속 목록을 예정·지난 탭으로 나눠 보인다(FR-A-02). */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: AppointmentRepository,
    private val clock: Clock,
) : ViewModel() {

    private val tab = MutableStateFlow(HomeTab.UPCOMING)
    private val loaded = MutableStateFlow<UiState<List<Appointment>>>(UiState.Loading)

    val uiState: StateFlow<HomeUiState> = combine(tab, loaded) { tab, loaded ->
        HomeUiState(tab = tab, appointments = loaded.forTab(tab, clock.instant()))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HomeUiState())

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            loaded.value = UiState.Loading
            loaded.value = try {
                UiState.Success(repository.getAppointments())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.toErrorState()
            }
        }
    }

    fun selectTab(selected: HomeTab) {
        tab.value = selected
    }
}

/**
 * 탭에 맞는 약속만 남기고 정렬한다. 예정은 가까운 순, 지난(취소 포함)은 최근 순이다.
 * 걸러낸 결과가 비면 [UiState.Empty]가 된다.
 */
internal fun UiState<List<Appointment>>.forTab(tab: HomeTab, now: Instant): UiState<List<AppointmentItem>> {
    val loaded = when (this) {
        UiState.Loading -> return UiState.Loading
        UiState.Empty -> return UiState.Empty
        is UiState.Error -> return this
        is UiState.Success -> data
    }
    val items = loaded.map { AppointmentItem(it, it.phaseAt(now)) }
    val filtered = when (tab) {
        HomeTab.UPCOMING -> items.filter { it.phase.isUpcoming }.sortedBy { it.appointment.startsAt }
        HomeTab.PAST -> items.filterNot { it.phase.isUpcoming }.sortedByDescending { it.appointment.startsAt }
    }
    return if (filtered.isEmpty()) UiState.Empty else UiState.Success(filtered)
}
