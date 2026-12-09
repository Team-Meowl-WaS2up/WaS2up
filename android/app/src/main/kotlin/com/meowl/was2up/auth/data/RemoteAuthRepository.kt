package com.meowl.was2up.auth.data

import android.util.Log
import com.meowl.was2up.auth.domain.AuthRepository
import com.meowl.was2up.auth.domain.LoginCanceledException
import com.meowl.was2up.auth.domain.LoginResult
import com.meowl.was2up.common.network.AppError
import com.meowl.was2up.common.platform.CurrentActivityProvider
import javax.inject.Inject

/** 화면 계층의 [AuthRepository]를 카카오 SDK·서버 로그인([AuthService])으로 구현한다(FR-U-01). */
class RemoteAuthRepository @Inject constructor(
    private val service: AuthService,
    private val activities: CurrentActivityProvider,
) : AuthRepository {
    override suspend fun loginWithKakao(): LoginResult {
        val activity = activities.current() ?: throw AppError(AppError.Kind.UNKNOWN, message = "로그인 창을 띄울 화면이 없습니다")
        val result = service.loginWithKakao(activity)
        val error = result.exceptionOrNull()
        if (error != null) Log.w(TAG, "카카오 로그인 실패", error)
        if (error is AppError && error.kind == AppError.Kind.CANCELLED) throw LoginCanceledException()
        return LoginResult(isNewUser = result.getOrThrow())
    }

    private companion object {
        const val TAG = "WaS2upLogin"
    }
}
