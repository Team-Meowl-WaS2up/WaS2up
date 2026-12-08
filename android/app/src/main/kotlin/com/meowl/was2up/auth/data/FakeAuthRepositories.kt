package com.meowl.was2up.auth.data

import com.meowl.was2up.auth.domain.AuthRepository
import com.meowl.was2up.auth.domain.HomeAddress
import com.meowl.was2up.auth.domain.LoginResult
import com.meowl.was2up.auth.domain.NicknameTakenException
import com.meowl.was2up.auth.domain.ProfileRepository
import kotlinx.coroutines.delay
import javax.inject.Inject

private const val FAKE_LATENCY_MS = 600L

/** 카카오 SDK·서버 연결(E3) 전까지 쓰는 가짜 로그인. 항상 새 사용자로 로그인해 프로필 입력 화면을 보인다. */
class FakeAuthRepository @Inject constructor() : AuthRepository {
    override suspend fun loginWithKakao(): LoginResult {
        delay(FAKE_LATENCY_MS)
        return LoginResult(isNewUser = true)
    }
}

/** 서버 연결 전까지 쓰는 가짜 프로필 저장. 닉네임 중복 처리를 확인할 수 있게 [TAKEN_NICKNAME]은 거절한다. */
class FakeProfileRepository @Inject constructor() : ProfileRepository {
    override suspend fun updateProfile(nickname: String, home: HomeAddress) {
        delay(FAKE_LATENCY_MS)
        if (nickname == TAKEN_NICKNAME) throw NicknameTakenException()
    }

    private companion object {
        const val TAKEN_NICKNAME = "중복"
    }
}
