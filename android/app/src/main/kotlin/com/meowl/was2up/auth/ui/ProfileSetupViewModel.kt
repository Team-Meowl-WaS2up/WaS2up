package com.meowl.was2up.auth.ui

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meowl.was2up.R
import com.meowl.was2up.auth.domain.HomeAddress
import com.meowl.was2up.auth.domain.NICKNAME_MAX_LENGTH
import com.meowl.was2up.auth.domain.NicknameTakenException
import com.meowl.was2up.auth.domain.ProfileRepository
import com.meowl.was2up.common.ui.toErrorState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileSetupUiState(
    val nickname: String = "",
    val homeAddress: HomeAddress? = null,
    val isSaving: Boolean = false,
    @param:StringRes val nicknameErrorRes: Int? = null,
    @param:StringRes val errorRes: Int? = null,
    val isSaved: Boolean = false,
) {
    val canSave: Boolean
        get() = nickname.isNotBlank() && homeAddress != null && !isSaving
}

/** SCR-01 프로필 입력: 닉네임과 집 주소(FR-U-02). */
@HiltViewModel
class ProfileSetupViewModel @Inject constructor(
    private val repository: ProfileRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileSetupUiState())
    val uiState: StateFlow<ProfileSetupUiState> = _uiState.asStateFlow()

    /** 최대 길이를 넘는 입력은 잘라 낸다. 고치기 시작하면 닉네임 오류를 지운다. */
    fun onNicknameChange(value: String) {
        _uiState.update { it.copy(nickname = value.take(NICKNAME_MAX_LENGTH), nicknameErrorRes = null) }
    }

    fun onHomeAddressSelected(address: HomeAddress) {
        _uiState.update { it.copy(homeAddress = address) }
    }

    fun save() {
        val state = _uiState.value
        val home = state.homeAddress
        if (!state.canSave || home == null) return
        _uiState.update { it.copy(isSaving = true, errorRes = null) }
        viewModelScope.launch {
            try {
                repository.updateProfile(state.nickname.trim(), home)
                _uiState.update { it.copy(isSaving = false, isSaved = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: NicknameTakenException) {
                _uiState.update { it.copy(isSaving = false, nicknameErrorRes = R.string.profile_nickname_taken) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isSaving = false, errorRes = e.toErrorState().messageRes) }
            }
        }
    }
}
