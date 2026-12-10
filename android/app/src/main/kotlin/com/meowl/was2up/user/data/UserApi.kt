package com.meowl.was2up.user.data

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Query

interface UserApi {
    @GET("api/v1/users/me")
    suspend fun me(): UserDto

    /** 닉네임·집 주소를 한 번에 저장·수정한다. 닉네임은 다른 사람과 같아도 된다. */
    @PUT("api/v1/users/me")
    suspend fun updateMe(@Body request: UpdateProfileRequest): UserDto

    /** 회원 탈퇴(204). 주선한 약속은 통째로, 다른 약속에서는 내 참여 정보만 지워진다. */
    @DELETE("api/v1/users/me")
    suspend fun deleteMe()

    /** 이메일이 정확히 같은 사용자(본인 제외, 최대 1명). 초대할 사람을 찾는다(FR-A-07). */
    @GET("api/v1/users")
    suspend fun search(@Query("email") email: String): List<UserSearchDto>
}

/** 프로필 입력 전에는 닉네임·집 주소가 null이다. */
@Serializable
data class UserDto(
    val id: Long,
    val nickname: String? = null,
    /** 카카오 계정 이메일. 카카오가 주지 않았으면 null. */
    val email: String? = null,
    val homeAddress: String? = null,
    val homeLat: Double? = null,
    val homeLng: Double? = null,
)

@Serializable
data class UpdateProfileRequest(
    val nickname: String,
    val homeAddress: String,
    val homeLat: Double,
    val homeLng: Double,
)

@Serializable
data class UserSearchDto(val id: Long, val nickname: String)
