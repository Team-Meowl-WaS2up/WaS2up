package com.meowl.was2up.common.ui

import androidx.annotation.StringRes
import com.meowl.was2up.R
import com.meowl.was2up.common.network.AppError
import java.io.IOException

/**
 * 화면 공통 상태(SRS 6.4, NFR-06). ViewModel은 이 타입을 StateFlow로 내보내고, 화면은 [StateContent]로 그린다.
 * 오류 문구는 strings.xml의 리소스 ID로 넘겨 ViewModel이 Context를 몰라도 되게 한다.
 */
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>

    data object Empty : UiState<Nothing>

    data class Error(@param:StringRes val messageRes: Int = R.string.common_error) : UiState<Nothing>

    data class Success<T>(val data: T) : UiState<T>
}

/** 예외를 화면 오류 상태로 바꾼다. 네트워크 오류는 연결 확인 문구를 보인다. */
fun Throwable.toErrorState(): UiState.Error = when {
    this is AppError -> UiState.Error(messageRes)
    this is IOException -> UiState.Error(R.string.common_error_network)
    else -> UiState.Error(R.string.common_error)
}
