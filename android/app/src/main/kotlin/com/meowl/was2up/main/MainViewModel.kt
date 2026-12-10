package com.meowl.was2up.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meowl.was2up.appointment.domain.AppointmentFilter
import com.meowl.was2up.appointment.domain.AppointmentRepository
import com.meowl.was2up.appointment.domain.AppointmentSummary
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.common.ui.toErrorState
import com.meowl.was2up.user.data.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 메인 화면에 보이는 가까운 약속 개수. */
const val MAIN_UPCOMING_COUNT = 2

data class MainUiState(
    /** 프로필을 읽기 전이거나 실패하면 null. 인사말에서 이름만 빠진다. */
    val nickname: String? = null,
    /** 시작 시각이 가까운 순으로 최대 [MAIN_UPCOMING_COUNT]개. */
    val upcoming: UiState<List<AppointmentSummary>> = UiState.Loading,
)

/** 메인 화면: 인사말과 곧 다가오는 약속(D-day). 목록 정렬은 서버가 한다. */
@HiltViewModel
class MainViewModel @Inject constructor(
    private val appointments: AppointmentRepository,
    private val users: UserRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() = fetch(showLoading = true)

    /** 다른 화면에서 돌아왔을 때. 보이던 내용은 그대로 두고 새로 받는다. */
    fun refresh() = fetch(showLoading = _uiState.value.upcoming is UiState.Error)

    private fun fetch(showLoading: Boolean) {
        viewModelScope.launch {
            if (showLoading) _uiState.update { it.copy(upcoming = UiState.Loading) }
            val nickname = try {
                users.me().getOrNull()?.nickname
            } catch (e: CancellationException) {
                throw e
            }
            val upcoming = try {
                val list = appointments.getAppointments(AppointmentFilter.UPCOMING)
                    .sortedBy { it.startsAt }
                    .take(MAIN_UPCOMING_COUNT)
                if (list.isEmpty()) UiState.Empty else UiState.Success(list)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.toErrorState()
            }
            _uiState.update { it.copy(nickname = nickname ?: it.nickname, upcoming = upcoming) }
        }
    }
}
