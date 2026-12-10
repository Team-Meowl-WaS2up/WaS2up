package com.meowl.was2up.user.dto

import com.meowl.was2up.user.entity.User
import jakarta.validation.constraints.DecimalMax
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

/** 닉네임과 집 주소를 한 번에 저장·수정한다(SRS 7.3). 앞뒤 공백은 서버가 지운다. */
data class UpdateProfileRequest(
    @field:NotBlank
    @field:Size(max = 20)
    val nickname: String,
    @field:NotBlank
    @field:Size(max = 255)
    val homeAddress: String,
    @field:DecimalMin("-90.0")
    @field:DecimalMax("90.0")
    val homeLat: Double,
    @field:DecimalMin("-180.0")
    @field:DecimalMax("180.0")
    val homeLng: Double,
)

/** 초대할 사용자를 찾는 검색 결과. 주소 같은 개인 정보는 담지 않는다. */
data class UserSearchResponse(
    val id: Long,
    val nickname: String,
)

/** 프로필 입력 전에는 닉네임과 집 주소가 null이다. */
data class UserResponse(
    val id: Long,
    val nickname: String?,
    /** 카카오 계정 이메일. 친구가 이 이메일로 나를 찾는다. */
    val email: String?,
    val homeAddress: String?,
    val homeLat: Double?,
    val homeLng: Double?,
) {
    companion object {
        fun from(user: User) =
            UserResponse(
                id = requireNotNull(user.id) { "저장된 사용자에는 id가 있어야 합니다." },
                nickname = user.nickname,
                email = user.email,
                homeAddress = user.homeAddress,
                homeLat = user.homeLat,
                homeLng = user.homeLng,
            )
    }
}
