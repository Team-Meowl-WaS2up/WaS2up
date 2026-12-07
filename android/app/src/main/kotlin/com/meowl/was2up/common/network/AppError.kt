package com.meowl.was2up.common.network

import androidx.annotation.StringRes
import com.meowl.was2up.R

/**
 * 화면에 보여 줄 수 있는 오류. 네트워크·서버·카카오 오류를 모두 이 타입 하나로 바꿔 ViewModel이 한 가지만 처리하게 한다(NFR-06).
 * [code]는 서버 오류 코드(`NICKNAME_ALREADY_EXISTS` 등)이고, 서버 응답이 아니면 null이다.
 */
class AppError(
    val kind: Kind,
    val code: String? = null,
    message: String? = null,
    cause: Throwable? = null,
) : Exception(message ?: kind.name, cause) {
    enum class Kind {
        /** 인터넷에 연결되지 않았거나 서버·카카오에 닿지 못했다. 재시도할 수 있다. */
        NETWORK,

        /** 로그인이 필요하거나 토큰이 만료됐다(401). */
        UNAUTHORIZED,
        FORBIDDEN,
        NOT_FOUND,

        /** 닉네임 중복, 이미 취소된 약속 등(409). [code]로 구분한다. */
        CONFLICT,
        BAD_REQUEST,
        SERVER,

        /** 카카오 API 할당량 초과. */
        QUOTA_EXCEEDED,

        /** 사용자가 카카오 로그인을 취소했다. 오류 문구를 보여 주지 않는다. */
        CANCELLED,
        UNKNOWN,
    }

    /** [com.meowl.was2up.common.ui.UiState.Error]에 넘길 기본 문구. 서버 코드별 문구가 필요하면 화면이 [code]로 따로 고른다. */
    @get:StringRes
    val messageRes: Int
        get() = when (kind) {
            Kind.NETWORK -> R.string.common_error_network
            else -> R.string.common_error
        }

    /** 다시 시도하면 성공할 수 있는 오류인가. */
    val isRetryable: Boolean get() = kind == Kind.NETWORK || kind == Kind.SERVER
}
