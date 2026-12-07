package com.meowl.was2up.auth.ui

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meowl.was2up.auth.domain.AuthRepository
import com.meowl.was2up.auth.domain.LoginCanceledException
import com.meowl.was2up.common.ui.toErrorState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LoginDestination { PROFILE_SETUP, HOME }

data class LoginUiState(
    val isLoading: Boolean = false,
    @param:StringRes val errorRes: Int? = null,
    /** 로그인에 성공하면 갈 화면. 화면이 이동한 뒤 [LoginViewModel.onNavigated]로 비운다. */
    val destination: LoginDestination? = null,
)

/** SCR-01 로그인(FR-U-01). */
@HiltViewModel
class LoginViewModel @Inject constructor(
    private val repository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun login() {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, errorRes = null) }
        viewModelScope.launch {
            val next = try {
                val result = repository.loginWithKakao()
                val destination = if (result.isNewUser) LoginDestination.PROFILE_SETUP else LoginDestination.HOME
                LoginUiState(destination = destination)
            } catch (e: CancellationException) {
                throw e
            } catch (e: LoginCanceledException) {
                LoginUiState()
            } catch (e: Exception) {
                LoginUiState(errorRes = e.toErrorState().messageRes)
            }
            _uiState.value = next
        }
    }

    fun onNavigated() {
        _uiState.update { it.copy(destination = null) }
    }
}
