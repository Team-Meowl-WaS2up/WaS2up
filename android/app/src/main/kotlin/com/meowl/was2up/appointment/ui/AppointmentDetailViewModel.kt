package com.meowl.was2up.appointment.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.AppointmentDetail
import com.meowl.was2up.appointment.domain.AppointmentNotFoundException
import com.meowl.was2up.appointment.domain.AppointmentRepository
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.common.ui.toErrorState
import com.meowl.was2up.navigation.AppointmentDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 약속 상세. */
@HiltViewModel
class AppointmentDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: AppointmentRepository,
) : ViewModel() {

    private val appointmentId = savedStateHandle.toRoute<AppointmentDetailRoute>().appointmentId

    private val _uiState = MutableStateFlow<UiState<AppointmentDetail>>(UiState.Loading)
    val uiState: StateFlow<UiState<AppointmentDetail>> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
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
}
