package com.meowl.was2up.appointment.ui

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.APPOINTMENT_TITLE_MAX_LENGTH
import com.meowl.was2up.appointment.domain.AppointmentEditRepository
import com.meowl.was2up.appointment.domain.AppointmentErrorCode
import com.meowl.was2up.appointment.domain.AppointmentNotFoundException
import com.meowl.was2up.appointment.domain.AppointmentPhase
import com.meowl.was2up.appointment.domain.AppointmentRepository
import com.meowl.was2up.common.network.AppError
import com.meowl.was2up.common.ui.DisplayZone
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.common.ui.toErrorState
import com.meowl.was2up.navigation.AppointmentEditRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import javax.inject.Inject

/** 새 약속의 기본 시각: 내일 저녁 7시. */
private val DEFAULT_START_TIME: LocalTime = LocalTime.of(19, 0)

/** 저장·취소가 끝난 뒤 화면이 할 일. */
sealed interface AppointmentEditResult {
    data class Created(val appointmentId: Long) : AppointmentEditResult
    data object Updated : AppointmentEditResult
    data object Canceled : AppointmentEditResult
}

data class AppointmentEditUiState(
    val isEdit: Boolean,
    /** 수정할 약속을 불러오는 상태. 생성 모드는 처음부터 Success다. */
    val form: UiState<Unit>,
    val title: String = "",
    val date: LocalDate,
    val time: LocalTime,
    /** 고른 시각이 지금보다 앞이면 저장할 수 없다(서버도 거부한다). */
    val isPastTime: Boolean = false,
    val isSubmitting: Boolean = false,
    @param:StringRes val errorRes: Int? = null,
    val result: AppointmentEditResult? = null,
) {
    val canSave: Boolean
        get() = title.isNotBlank() && !isPastTime && !isSubmitting
}

/** SCR-04 약속 생성·수정과 취소(FR-A-01, FR-A-04, FR-A-05). 시각은 서울 시간으로 입력받아 UTC로 보낸다. */
@HiltViewModel
class AppointmentEditViewModel internal constructor(
    private val appointmentId: Long?,
    private val repository: AppointmentRepository,
    private val editRepository: AppointmentEditRepository,
    private val clock: Clock,
) : ViewModel() {

    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        repository: AppointmentRepository,
        editRepository: AppointmentEditRepository,
        clock: Clock,
    ) : this(savedStateHandle.toRoute<AppointmentEditRoute>().appointmentId, repository, editRepository, clock)

    private val _uiState = MutableStateFlow(initialState())
    val uiState: StateFlow<AppointmentEditUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    private fun initialState(): AppointmentEditUiState {
        val tomorrow = LocalDate.now(clock.withZone(DisplayZone)).plusDays(1)
        return AppointmentEditUiState(
            isEdit = appointmentId != null,
            form = if (appointmentId == null) UiState.Success(Unit) else UiState.Loading,
            date = tomorrow,
            time = DEFAULT_START_TIME,
        )
    }

    /** 수정 모드에서 기존 약속을 불러와 입력 칸을 채운다. 주선자의 예정 약속만 고칠 수 있다. */
    fun load() {
        val id = appointmentId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(form = UiState.Loading) }
            try {
                val detail = repository.getAppointment(id)
                if (!detail.isHost || detail.phase != AppointmentPhase.UPCOMING) {
                    _uiState.update { it.copy(form = UiState.Error(R.string.appointment_edit_unavailable)) }
                    return@launch
                }
                val startsAt = detail.startsAt.atZone(DisplayZone)
                _uiState.update {
                    it.copy(
                        form = UiState.Success(Unit),
                        title = detail.title,
                        date = startsAt.toLocalDate(),
                        time = startsAt.toLocalTime(),
                    ).withPastCheck()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppointmentNotFoundException) {
                _uiState.update { it.copy(form = UiState.Error(R.string.appointment_not_found)) }
            } catch (e: Exception) {
                _uiState.update { it.copy(form = e.toErrorState()) }
            }
        }
    }

    fun onTitleChange(value: String) {
        _uiState.update { it.copy(title = value.take(APPOINTMENT_TITLE_MAX_LENGTH), errorRes = null) }
    }

    fun onDateChange(date: LocalDate) {
        _uiState.update { it.copy(date = date, errorRes = null).withPastCheck() }
    }

    fun onTimeChange(time: LocalTime) {
        _uiState.update { it.copy(time = time, errorRes = null).withPastCheck() }
    }

    fun save() {
        val state = _uiState.value.withPastCheck()
        _uiState.value = state
        if (!state.canSave) return
        val title = state.title.trim()
        val startsAt = state.startsAt()
        submit {
            if (appointmentId == null) {
                AppointmentEditResult.Created(editRepository.createAppointment(title, startsAt).id)
            } else {
                editRepository.updateAppointment(appointmentId, title, startsAt)
                AppointmentEditResult.Updated
            }
        }
    }

    /** 약속 취소(FR-A-05). 화면에서 한 번 더 확인받은 뒤 부른다. */
    fun cancelAppointment() {
        val id = appointmentId ?: return
        if (_uiState.value.isSubmitting) return
        submit {
            editRepository.cancelAppointment(id)
            AppointmentEditResult.Canceled
        }
    }

    private fun submit(action: suspend () -> AppointmentEditResult) {
        _uiState.update { it.copy(isSubmitting = true, errorRes = null) }
        viewModelScope.launch {
            try {
                val result = action()
                _uiState.update { it.copy(isSubmitting = false, result = result) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isSubmitting = false, errorRes = e.toEditErrorRes()) }
            }
        }
    }

    private fun AppointmentEditUiState.withPastCheck() = copy(isPastTime = !startsAt().isAfter(clock.instant()))
}

internal fun AppointmentEditUiState.startsAt(): Instant = ZonedDateTime.of(date, time, DisplayZone).toInstant()

@StringRes
private fun Exception.toEditErrorRes(): Int =
    if (this is AppError && code == AppointmentErrorCode.CANCELED) {
        R.string.appointment_already_canceled
    } else {
        toErrorState().messageRes
    }
