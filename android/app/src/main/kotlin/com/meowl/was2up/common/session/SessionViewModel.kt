package com.meowl.was2up.common.session

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** 액티비티가 로그인 상태에 따라 시작 화면을 고르려고 쓴다. 화면 ViewModel은 [SessionManager]를 직접 주입받아도 된다. */
@HiltViewModel
class SessionViewModel @Inject constructor(
    session: SessionManager,
) : ViewModel() {
    val state: StateFlow<SessionState> = session.state
}
