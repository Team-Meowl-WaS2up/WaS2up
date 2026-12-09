package com.meowl.was2up.settings.ui

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meowl.was2up.R
import com.meowl.was2up.auth.domain.HomeAddress
import com.meowl.was2up.auth.domain.NICKNAME_MAX_LENGTH
import com.meowl.was2up.auth.domain.NicknameTakenException
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.common.ui.toErrorState
import com.meowl.was2up.settings.domain.AccountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val profile: UiState<Unit> = UiState.Loading,
    val nickname: String = "",
    val home: HomeAddress? = null,
    /** 서버에 저장된 값. 바뀐 것이 있을 때만 저장 버튼을 켠다. */
    val savedNickname: String = "",
    val savedHome: HomeAddress? = null,
    val isSaving: Boolean = false,
    /** 로그아웃·탈퇴 중. 다른 버튼을 막는다. */
    val isLeaving: Boolean = false,
    @param:StringRes val nicknameErrorRes: Int? = null,
    @param:StringRes val errorRes: Int? = null,
    /** 저장을 마쳤다는 안내. 다시 고치기 시작하면 지운다. */
    val justSaved: Boolean = false,
) {
    val canSave: Boolean
        get() = nickname.isNotBlank() && home != null && !isSaving && !isLeaving &&
            (nickname.trim() != savedNickname || home != savedHome)
}

/**
 * SCR-08 설정: 프로필 수정(FR-U-03), 로그아웃(FR-U-04), 회원 탈퇴(FR-U-05).
 * 로그아웃·탈퇴가 끝나면 세션이 바뀌어 앱이 로그인 화면으로 돌아가므로 이 화면은 이동을 따로 하지 않는다.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val account: AccountRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(profile = UiState.Loading) }
            try {
                val profile = account.getProfile()
                val nickname = profile.nickname.orEmpty()
                _uiState.update {
                    it.copy(
                        profile = UiState.Success(Unit),
                        nickname = nickname,
                        savedNickname = nickname,
                        home = profile.home,
                        savedHome = profile.home,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(profile = e.toErrorState()) }
            }
        }
    }

    fun onNicknameChange(value: String) {
        _uiState.update { it.copy(nickname = value.take(NICKNAME_MAX_LENGTH), nicknameErrorRes = null, errorRes = null, justSaved = false) }
    }

    fun onHomeSelected(home: HomeAddress) {
        _uiState.update { it.copy(home = home, errorRes = null, justSaved = false) }
    }

    fun saveProfile() {
        val state = _uiState.value
        val home = state.home
        if (!state.canSave || home == null) return
        val nickname = state.nickname.trim()
        _uiState.update { it.copy(isSaving = true, errorRes = null) }
        viewModelScope.launch {
            try {
                account.updateProfile(nickname, home)
                _uiState.update {
                    it.copy(isSaving = false, nickname = nickname, savedNickname = nickname, savedHome = home, justSaved = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: NicknameTakenException) {
                _uiState.update { it.copy(isSaving = false, nicknameErrorRes = R.string.profile_nickname_taken) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isSaving = false, errorRes = e.toErrorState().messageRes) }
            }
        }
    }

    fun logout() = leave { account.logout() }

    /** 회원 탈퇴. 화면에서 한 번 더 확인받은 뒤 부른다. 실패하면 아무것도 바뀌지 않고 문구만 보인다. */
    fun withdraw() = leave { account.withdraw() }

    private fun leave(action: suspend () -> Unit) {
        if (_uiState.value.isLeaving) return
        _uiState.update { it.copy(isLeaving = true, errorRes = null) }
        viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLeaving = false, errorRes = e.toErrorState().messageRes) }
            }
        }
    }
}
