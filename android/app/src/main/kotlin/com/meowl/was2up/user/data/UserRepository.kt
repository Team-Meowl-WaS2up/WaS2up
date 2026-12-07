package com.meowl.was2up.user.data

import com.meowl.was2up.common.network.apiCall
import com.meowl.was2up.common.session.SessionManager
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserRepository @Inject constructor(
    private val api: UserApi,
    private val session: SessionManager,
) {
    suspend fun me(): Result<UserDto> = apiCall { api.me() }

    /** 저장에 성공하면 세션이 READY가 돼 홈으로 갈 수 있다(FR-U-02). */
    suspend fun saveProfile(request: UpdateProfileRequest): Result<UserDto> =
        apiCall { api.updateMe(request) }.onSuccess { session.onProfileCompleted() }

    suspend fun search(nickname: String): Result<List<UserSearchDto>> = apiCall { api.search(nickname.trim()) }
}
