package com.meowl.was2up.appointment.ui

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.AppointmentDetail
import com.meowl.was2up.appointment.domain.AppointmentEditRepository
import com.meowl.was2up.appointment.domain.AppointmentErrorCode
import com.meowl.was2up.appointment.domain.AppointmentNotFoundException
import com.meowl.was2up.appointment.domain.AppointmentRepository
import com.meowl.was2up.appointment.domain.ParticipantErrorCode
import com.meowl.was2up.appointment.domain.ParticipantRepository
import com.meowl.was2up.common.network.AppError
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.common.ui.toErrorState
import com.meowl.was2up.navigation.AppointmentDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 상세 화면에서 실행 중인 삭제·나가기 상태. [isClosed]가 되면 화면을 닫는다. */
data class DetailActionState(
    val isWorking: Boolean = false,
    @param:StringRes val errorRes: Int? = null,
    val isClosed: Boolean = false,
)

/** SCR-03 약속 상세(FR-A-03), 지난·취소 약속 삭제(FR-A-06), 참여자의 약속 나가기(FR-A-07). */
@HiltViewModel
class AppointmentDetailViewModel internal constructor(
    private val appointmentId: Long,
    private val repository: AppointmentRepository,
    private val editRepository: AppointmentEditRepository,
    private val participantRepository: ParticipantRepository,
) : ViewModel() {

    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        repository: AppointmentRepository,
        editRepository: AppointmentEditRepository,
        participantRepository: ParticipantRepository,
    ) : this(
        savedStateHandle.toRoute<AppointmentDetailRoute>().appointmentId,
        repository,
        editRepository,
        participantRepository,
    )

    private val _uiState = MutableStateFlow<UiState<AppointmentDetail>>(UiState.Loading)
    val uiState: StateFlow<UiState<AppointmentDetail>> = _uiState.asStateFlow()

    private val _actionState = MutableStateFlow(DetailActionState())
    val actionState: StateFlow<DetailActionState> = _actionState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun load() = fetch(showLoading = true)

    /** 수정·초대 화면에서 돌아왔을 때. 보이던 내용을 둔 채 새로 불러온다. */
    fun refresh() {
        if (_actionState.value.isClosed) return
        fetch(showLoading = _uiState.value !is UiState.Success)
    }

    private fun fetch(showLoading: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (showLoading) _uiState.value = UiState.Loading
            _uiState.value = try {
                UiState.Success(repository.getAppointment(appointmentId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppointmentNotFoundException) {
                UiState.Error(R.string.appointment_not_found)
            } catch (e: Exception) {
                e.toErrorState()
            }
        }
    }

    /** 약속 삭제(FR-A-06). 화면에서 한 번 더 확인받은 뒤 부른다. */
    fun delete() = runClosingAction(
        action = { editRepository.deleteAppointment(appointmentId) },
        errorRes = { e ->
            if (e is AppError && e.code == AppointmentErrorCode.NOT_DELETABLE) R.string.appointment_not_deletable else null
        },
    )

    /**
     * 참여자가 약속에서 나간다(FR-A-07). 화면에서 한 번 더 확인받은 뒤 부른다.
     * 이미 빠져 있으면(PARTICIPANT_NOT_FOUND) 나간 것과 같으니 화면을 닫는다.
     */
    fun leave() {
        val me = (_uiState.value as? UiState.Success)?.data?.participants?.firstOrNull { it.isMe } ?: return
        runClosingAction(
            action = {
                try {
                    participantRepository.removeParticipant(appointmentId, me.userId)
                } catch (e: AppError) {
                    if (e.code != ParticipantErrorCode.PARTICIPANT_NOT_FOUND) throw e
                }
            },
            errorRes = { e ->
                if (e is AppError && e.code == ParticipantErrorCode.HOST_CANNOT_LEAVE) R.string.appointment_host_cannot_leave else null
            },
        )
    }

    /** 성공하면 화면을 닫는 동작(삭제·나가기). [errorRes]가 null을 주면 공통 오류 문구를 쓴다. */
    private fun runClosingAction(action: suspend () -> Unit, errorRes: (Exception) -> Int?) {
        if (_actionState.value.isWorking) return
        _actionState.update { it.copy(isWorking = true, errorRes = null) }
        viewModelScope.launch {
            try {
                action()
                _actionState.update { it.copy(isWorking = false, isClosed = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val messageRes = errorRes(e) ?: e.toErrorState().messageRes
                _actionState.update { it.copy(isWorking = false, errorRes = messageRes) }
            }
        }
    }
}
