package com.meowl.was2up.auth.service

import com.meowl.was2up.auth.client.KakaoUserClient
import com.meowl.was2up.auth.dto.LoginResponse
import com.meowl.was2up.user.entity.User
import com.meowl.was2up.user.repository.UserRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service

@Service
class AuthService(
    private val kakaoUserClient: KakaoUserClient,
    private val users: UserRepository,
    private val tokenProvider: JwtTokenProvider,
) {
    /**
     * 카카오 토큰을 확인하고 가입(처음이면)과 로그인을 한 번에 처리한다(FR-U-01).
     * 외부 호출이 DB 연결을 붙잡지 않도록 이 메서드에는 트랜잭션을 걸지 않는다.
     */
    fun loginWithKakao(kakaoAccessToken: String): LoginResponse {
        val profile = kakaoUserClient.fetchProfile(kakaoAccessToken)
        val kakaoId = profile.id
        val user = (users.findByKakaoId(kakaoId) ?: createUser(kakaoId)).also { syncEmail(it, profile.email) }
        val userId = requireNotNull(user.id) { "저장된 사용자에는 id가 있어야 합니다." }
        // 가입만 하고 프로필 입력 전에 앱을 껐다면 다음 로그인에서도 프로필 입력 화면으로 보낸다.
        return LoginResponse(accessToken = tokenProvider.issue(userId), isNewUser = user.nickname == null)
    }

    /** 카카오가 준 이메일을 저장·갱신한다. 이미 다른 사용자가 쓰는 이메일이면 건드리지 않는다. */
    private fun syncEmail(
        user: User,
        email: String?,
    ) {
        val normalized = email?.trim()?.takeIf { it.isNotEmpty() } ?: return
        if (normalized.equals(user.email, ignoreCase = true)) return
        if (users.existsByEmailIgnoreCase(normalized)) return
        user.email = normalized
        try {
            users.saveAndFlush(user)
        } catch (e: DataIntegrityViolationException) {
            user.email = null
        }
    }

    private fun createUser(kakaoId: Long): User =
        try {
            users.saveAndFlush(User(kakaoId = kakaoId))
        } catch (e: DataIntegrityViolationException) {
            // 같은 계정의 첫 로그인 요청이 동시에 들어와 다른 요청이 먼저 만들었다.
            users.findByKakaoId(kakaoId) ?: throw e
        }
}
