package com.meowl.was2up.appointment.ui

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.AppointmentDetail
import com.meowl.was2up.appointment.domain.AppointmentErrorCode
import com.meowl.was2up.appointment.domain.AppointmentNotFoundException
import com.meowl.was2up.appointment.domain.AppointmentPhase
import com.meowl.was2up.appointment.domain.AppointmentRepository
import com.meowl.was2up.appointment.domain.ParticipantErrorCode
import com.meowl.was2up.appointment.domain.ParticipantRepository
import com.meowl.was2up.appointment.domain.UserSummary
import com.meowl.was2up.common.network.AppError
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.common.ui.toErrorState
import com.meowl.was2up.navigation.InviteRoute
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

/** 입력을 멈추고 이만큼 지나면 닉네임을 검색한다. */
const val NICKNAME_SEARCH_DEBOUNCE_MS = 300L

data class InviteUiState(
    /** 초대할 약속. 참여자 목록과 이미 초대한 사람 표시에 쓴다. */
    val appointment: UiState<AppointmentDetail> = UiState.Loading,
    val query: String = "",
    /** 검색어가 비어 있으면 null. */
    val results: UiState<List<UserSummary>>? = null,
    /** 초대하거나 내보내는 중인 사용자. 버튼을 잠시 막는다. */
    val busyUserIds: Set<Long> = emptySet(),
    @param:StringRes val errorRes: Int? = null,
) {
    /** 이미 참여 중인 사용자 ID. 검색 결과에서 "참여 중"으로 보인다. */
    val participantIds: Set<Long>
        get() = (appointment as? UiState.Success)?.data?.participants?.map { it.userId }?.toSet().orEmpty()
}

/** SCR-05 친구 초대: 닉네임으로 찾아 초대하고, 초대한 사람을 내보낸다(FR-A-07). 주선자의 예정 약속에서만 쓴다. */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class InviteViewModel internal constructor(
    private val appointmentId: Long,
    private val repository: AppointmentRepository,
    private val participants: ParticipantRepository,
) : ViewModel() {

    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        repository: AppointmentRepository,
        participants: ParticipantRepository,
    ) : this(savedStateHandle.toRoute<InviteRoute>().appointmentId, repository, participants)

    private val _uiState = MutableStateFlow(InviteUiState())
    val uiState: StateFlow<InviteUiState> = _uiState.asStateFlow()

    private val queries = MutableStateFlow("")

    init {
        load()
        viewModelScope.launch {
            queries
                .debounce(NICKNAME_SEARCH_DEBOUNCE_MS)
                .distinctUntilChanged()
                .collectLatest { search(it.trim()) }
        }
    }

    fun load() = fetch(showLoading = true)

    private fun fetch(showLoading: Boolean) {
        viewModelScope.launch {
            if (showLoading) _uiState.update { it.copy(appointment = UiState.Loading) }
            val appointment = try {
                val detail = repository.getAppointment(appointmentId)
                if (detail.isHost && detail.phase == AppointmentPhase.UPCOMING) {
                    UiState.Success(detail)
                } else {
                    UiState.Error(R.string.invite_unavailable)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppointmentNotFoundException) {
                UiState.Error(R.string.appointment_not_found)
            } catch (e: Exception) {
                e.toErrorState()
            }
            _uiState.update { it.copy(appointment = appointment) }
        }
    }

    fun onQueryChange(value: String) {
        _uiState.update { it.copy(query = value, errorRes = null) }
        queries.value = value
        if (value.isBlank()) _uiState.update { it.copy(results = null) }
    }

    /** 검색 결과 오류 화면의 "다시 시도". */
    fun retrySearch() {
        val query = _uiState.value.query.trim()
        viewModelScope.launch { search(query) }
    }

    fun invite(user: UserSummary) {
        runForUser(user.id) {
            val detail = participants.invite(appointmentId, user.id)
            _uiState.update { it.copy(appointment = UiState.Success(detail)) }
        }
    }

    /** 참여자를 내보낸다. 화면에서 한 번 더 확인받은 뒤 부른다. 주선자 자신은 내보낼 수 없다. */
    fun remove(userId: Long) {
        runForUser(userId) {
            participants.removeParticipant(appointmentId, userId)
            _uiState.update { state ->
                val detail = (state.appointment as? UiState.Success)?.data ?: return@update state
                state.copy(appointment = UiState.Success(detail.copy(participants = detail.participants.filterNot { it.userId == userId })))
            }
        }
    }

    private suspend fun search(query: String) {
        if (query.isEmpty()) {
            _uiState.update { it.copy(results = null) }
            return
        }
        _uiState.update { it.copy(results = UiState.Loading) }
        val results = try {
            val found = participants.searchUsers(query)
            if (found.isEmpty()) UiState.Empty else UiState.Success(found)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.toErrorState()
        }
        _uiState.update { it.copy(results = results) }
    }

    /** 같은 사용자에 대한 요청이 겹치지 않게 막고, 실패는 화면 아래 문구로 보인다. */
    private fun runForUser(userId: Long, action: suspend () -> Unit) {
        if (userId in _uiState.value.busyUserIds) return
        _uiState.update { it.copy(busyUserIds = it.busyUserIds + userId, errorRes = null) }
        viewModelScope.launch {
            val errorRes = try {
                action()
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.toInviteErrorRes()
            }
            _uiState.update { it.copy(busyUserIds = it.busyUserIds - userId, errorRes = errorRes) }
            // 이미 초대됐거나 이미 나간 사람이면 화면이 낡은 것이니 참여자 목록을 새로 받는다.
            if (errorRes == R.string.invite_already_participant || errorRes == R.string.invite_participant_gone) {
                fetch(showLoading = false)
            }
        }
    }
}

@StringRes
private fun Exception.toInviteErrorRes(): Int = when ((this as? AppError)?.code) {
    ParticipantErrorCode.ALREADY_PARTICIPANT -> R.string.invite_already_participant
    ParticipantErrorCode.USER_NOT_FOUND -> R.string.invite_user_not_found
    ParticipantErrorCode.PARTICIPANT_NOT_FOUND -> R.string.invite_participant_gone
    AppointmentErrorCode.CANCELED -> R.string.appointment_already_canceled
    else -> toErrorState().messageRes
}
