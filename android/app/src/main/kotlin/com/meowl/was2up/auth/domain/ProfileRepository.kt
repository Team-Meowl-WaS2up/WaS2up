package com.meowl.was2up.auth.domain

/** 닉네임 최대 길이(서버 UpdateProfileRequest와 같다). */
const val NICKNAME_MAX_LENGTH = 20

data class HomeAddress(
    val address: String,
    val lat: Double,
    val lng: Double,
)

/** 다른 사용자가 이미 쓰는 닉네임이다(서버 409 NICKNAME_ALREADY_EXISTS). */
class NicknameTakenException : Exception("Nickname already exists")

interface ProfileRepository {
    /**
     * 닉네임과 집 주소를 저장한다(`PUT /users/me`, FR-U-02).
     * @throws NicknameTakenException 닉네임이 겹치면
     */
    suspend fun updateProfile(nickname: String, home: HomeAddress)
}
