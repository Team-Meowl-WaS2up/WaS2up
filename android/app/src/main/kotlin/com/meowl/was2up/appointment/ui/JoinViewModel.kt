package com.meowl.was2up.appointment.ui

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.AppointmentErrorCode
import com.meowl.was2up.appointment.domain.ParticipantErrorCode
import com.meowl.was2up.appointment.domain.ParticipantRepository
import com.meowl.was2up.common.network.AppError
import com.meowl.was2up.common.ui.toErrorState
import com.meowl.was2up.navigation.JoinRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface JoinUiState {
    data object Joining : JoinUiState

    /** 들어온 약속의 ID. 화면이 상세로 보낸다. */
    data class Joined(val appointmentId: Long) : JoinUiState

    data class Failed(@param:StringRes val messageRes: Int) : JoinUiState
}

/** 초대 링크의 코드로 약속에 들어온다. 이미 참여 중이어도 같은 결과다. */
@HiltViewModel
class JoinViewModel internal constructor(
    private val code: String,
    private val participants: ParticipantRepository,
) : ViewModel() {

    @Inject
    constructor(savedStateHandle: SavedStateHandle, participants: ParticipantRepository) :
        this(savedStateHandle.toRoute<JoinRoute>().code, participants)

    private val _uiState = MutableStateFlow<JoinUiState>(JoinUiState.Joining)
    val uiState: StateFlow<JoinUiState> = _uiState.asStateFlow()

    init {
        join()
    }

    fun join() {
        _uiState.value = JoinUiState.Joining
        viewModelScope.launch {
            _uiState.value = try {
                JoinUiState.Joined(participants.joinByCode(code))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                JoinUiState.Failed(e.toJoinErrorRes())
            }
        }
    }
}

@StringRes
private fun Exception.toJoinErrorRes(): Int = when ((this as? AppError)?.code) {
    ParticipantErrorCode.INVITE_CODE_NOT_FOUND -> R.string.join_not_found
    AppointmentErrorCode.CANCELED, "APPOINTMENT_NOT_UPCOMING" -> R.string.join_unavailable
    else -> toErrorState().messageRes
}
