package com.meowl.was2up.auth.data

import android.content.Context
import com.kakao.sdk.common.model.ClientError
import com.kakao.sdk.common.model.ClientErrorCause
import com.kakao.sdk.user.UserApiClient
import com.meowl.was2up.common.network.AppError
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/** 카카오 로그인 SDK 앞의 얇은 경계. 테스트에서는 가짜로 바꾼다. */
interface KakaoLoginClient {
    /**
     * 카카오로 로그인해 카카오 액세스 토큰을 돌려준다. 카카오톡이 있으면 카카오톡으로, 없으면 카카오 계정(웹)으로 한다.
     * [activityContext]는 로그인 화면을 띄울 Activity여야 한다.
     * 사용자가 취소하면 [AppError.Kind.CANCELLED]를 던진다.
     */
    suspend fun login(activityContext: Context): String

    /** 카카오 쪽 로그인 상태를 지운다. 실패해도 앱 로그아웃은 막지 않는다. */
    suspend fun logout()

    /** 카카오 계정과 이 앱의 연결을 끊는다(탈퇴 시 동의 기록 삭제). */
    suspend fun unlink()
}

@Singleton
class KakaoSdkLoginClient @Inject constructor() : KakaoLoginClient {
    override suspend fun login(activityContext: Context): String {
        return withEmailConsent(activityContext, loginToken(activityContext))
    }

    private suspend fun loginToken(activityContext: Context): String {
        val client = UserApiClient.instance
        if (client.isKakaoTalkLoginAvailable(activityContext)) {
            try {
                return loginWith { callback -> client.loginWithKakaoTalk(activityContext, callback = callback) }
            } catch (e: AppError) {
                // 카카오톡 로그인에서 사용자가 취소했다면 다시 묻지 않는다. 그 외(앱 연결 실패 등)는 계정 로그인으로 넘어간다.
                if (e.kind == AppError.Kind.CANCELLED) throw e
            }
        }
        return loginWith { callback -> client.loginWithKakaoAccount(activityContext, callback = callback) }
    }

    /**
     * 친구가 이메일로 나를 찾으려면 카카오 계정 이메일 동의가 필요하다. 아직 동의하지 않았으면 동의 화면을 한 번 더 띄운다.
     * 이메일은 없어도 로그인은 되므로, 동의를 거절하거나 확인에 실패하면 받은 토큰을 그대로 쓴다.
     */
    private suspend fun withEmailConsent(activityContext: Context, token: String): String {
        val client = UserApiClient.instance
        val agreed = suspendCancellableCoroutine<Boolean?> { cont ->
            client.scopes(listOf(EMAIL_SCOPE)) { info, error ->
                cont.resume(if (error != null) null else info?.scopes?.firstOrNull { it.id == EMAIL_SCOPE }?.agreed)
            }
        }
        if (agreed != false) return token
        return suspendCancellableCoroutine { cont ->
            client.loginWithNewScopes(activityContext, listOf(EMAIL_SCOPE)) { newToken, error ->
                cont.resume(if (error == null && newToken != null) newToken.accessToken else token)
            }
        }
    }

    override suspend fun logout() {
        suspendCancellableCoroutine { cont ->
            UserApiClient.instance.logout { cont.resume(Unit) }
        }
    }

    override suspend fun unlink() {
        suspendCancellableCoroutine { cont ->
            UserApiClient.instance.unlink { error ->
                if (error == null) cont.resume(Unit) else cont.resumeWith(Result.failure(error))
            }
        }
    }

    private suspend fun loginWith(
        start: ((com.kakao.sdk.auth.model.OAuthToken?, Throwable?) -> Unit) -> Unit,
    ): String = suspendCancellableCoroutine { cont ->
        start { token, error ->
            when {
                error is ClientError && error.reason == ClientErrorCause.Cancelled ->
                    cont.resumeWith(Result.failure(AppError(AppError.Kind.CANCELLED, cause = error)))
                error != null -> cont.resumeWith(
                    Result.failure(AppError(AppError.Kind.UNKNOWN, message = error.message, cause = error)),
                )
                token != null -> cont.resume(token.accessToken)
                else -> cont.resumeWith(Result.failure(AppError(AppError.Kind.UNKNOWN, message = "카카오 로그인 결과가 없습니다")))
            }
        }
    }

    private companion object {
        const val EMAIL_SCOPE = "account_email"
    }
}
