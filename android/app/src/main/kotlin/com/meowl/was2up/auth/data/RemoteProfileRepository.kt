package com.meowl.was2up.auth.data

import com.meowl.was2up.auth.domain.HomeAddress
import com.meowl.was2up.auth.domain.NicknameTakenException
import com.meowl.was2up.auth.domain.ProfileRepository
import com.meowl.was2up.common.network.AppError
import com.meowl.was2up.user.data.UpdateProfileRequest
import com.meowl.was2up.user.data.UserRepository
import javax.inject.Inject

/** 닉네임·집 주소를 `PUT /users/me`로 저장한다(FR-U-02). 닉네임이 겹치면(409) [NicknameTakenException]. */
class RemoteProfileRepository @Inject constructor(
    private val users: UserRepository,
) : ProfileRepository {
    override suspend fun updateProfile(nickname: String, home: HomeAddress) {
        val error = users.saveProfile(UpdateProfileRequest(nickname, home.address, home.lat, home.lng)).exceptionOrNull()
        if (error is AppError && error.code == NICKNAME_TAKEN_CODE) throw NicknameTakenException()
        if (error != null) throw error
    }

    private companion object {
        const val NICKNAME_TAKEN_CODE = "NICKNAME_ALREADY_EXISTS"
    }
}
