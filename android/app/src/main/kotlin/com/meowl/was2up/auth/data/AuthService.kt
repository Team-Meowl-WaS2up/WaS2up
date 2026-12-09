package com.meowl.was2up.auth.data

import android.content.Context
import com.meowl.was2up.common.network.AppError
import com.meowl.was2up.common.network.apiCall
import com.meowl.was2up.common.session.SessionManager
import com.meowl.was2up.user.data.UserApi
import javax.inject.Inject
import javax.inject.Singleton

/** 카카오 로그인 → 서버 JWT 발급 → 저장(FR-U-01), 로그아웃(FR-U-04), 회원 탈퇴(FR-U-05). 화면용 [com.meowl.was2up.auth.domain.AuthRepository]는 이 클래스를 감싼다. */
@Singleton
class AuthService @Inject constructor(
    private val kakao: KakaoLoginClient,
    private val api: AuthApi,
    private val users: UserApi,
    private val session: SessionManager,
) {
    /**
     * 성공하면 세션이 [com.meowl.was2up.common.session.SessionState.NEEDS_PROFILE] 또는 READY로 바뀌고,
     * 프로필 입력이 필요한지(isNewUser)를 돌려준다. 사용자가 취소하면 [AppError.Kind.CANCELLED]로 실패한다.
     */
    suspend fun loginWithKakao(activityContext: Context): Result<Boolean> {
        val kakaoToken = try {
            kakao.login(activityContext)
        } catch (e: AppError) {
            return Result.failure(e)
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (e: Throwable) {
            return Result.failure(AppError(AppError.Kind.UNKNOWN, message = e.message, cause = e))
        }
        return apiCall { api.loginWithKakao(KakaoLoginRequest(kakaoToken)) }.map { response ->
            session.onLoggedIn(response.accessToken, response.isNewUser)
            response.isNewUser
        }
    }

    /** 앱에 저장된 토큰을 지우고 로그인 화면으로 돌아가게 한다. 카카오 쪽 로그아웃이 실패해도 앱 로그아웃은 끝낸다. */
    suspend fun logout() {
        runCatching { kakao.logout() }
        session.onLoggedOut()
    }

    /**
     * 회원 탈퇴(FR-U-05). 서버에서 먼저 지우고(되돌릴 수 없는 쪽), 성공하면 카카오 연결을 끊어 "정보 제공 동의" 기록도 지운다.
     * 연결 끊기가 실패해도 우리 쪽 탈퇴는 이미 끝났으므로 앱은 로그아웃 상태가 된다. 서버 삭제가 실패하면 아무것도 바꾸지 않는다.
     */
    suspend fun withdraw(): Result<Unit> = apiCall { users.deleteMe() }.onSuccess {
        runCatching { kakao.unlink() }
        session.onLoggedOut()
    }
}
