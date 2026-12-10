package com.meowl.was2up.user.service

import com.meowl.was2up.common.error.ApiException
import com.meowl.was2up.common.error.ErrorCode
import com.meowl.was2up.user.dto.UpdateProfileRequest
import com.meowl.was2up.user.dto.UserResponse
import com.meowl.was2up.user.dto.UserSearchResponse
import com.meowl.was2up.user.entity.User
import com.meowl.was2up.user.repository.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class UserService(
    private val users: UserRepository,
) {
    @Transactional(readOnly = true)
    fun getMe(userId: Long): UserResponse = UserResponse.from(find(userId))

    /** 이메일이 정확히 같은 사용자를 찾는다(대소문자 무시). 본인과 없는 이메일은 빈 목록이다(FR-A-07). */
    @Transactional(readOnly = true)
    fun search(
        userId: Long,
        email: String,
    ): List<UserSearchResponse> {
        val query = email.trim()
        if (query.isEmpty()) throw ApiException(ErrorCode.INVALID_REQUEST, "찾을 이메일을 입력해 주세요.")
        val found = users.findByEmailIgnoreCase(query) ?: return emptyList()
        if (found.id == userId || found.nickname == null) return emptyList()
        return listOf(UserSearchResponse(id = requireNotNull(found.id), nickname = requireNotNull(found.nickname)))
    }

    @Transactional
    fun updateMe(
        userId: Long,
        request: UpdateProfileRequest,
    ): UserResponse {
        val user = find(userId)
        val nickname = request.nickname.trim()
        user.nickname = nickname
        user.homeAddress = request.homeAddress.trim()
        user.homeLat = request.homeLat
        user.homeLng = request.homeLng
        users.saveAndFlush(user)
        return UserResponse.from(user)
    }

    /** 회원 탈퇴(FR-U-05). 내가 주선한 약속은 통째로, 다른 약속에서는 내 참여 정보만 사라진다(SRS 10장 8번). */
    @Transactional
    fun deleteMe(userId: Long) {
        find(userId)
        users.deleteCascadingById(userId)
    }

    /** 토큰은 유효한데 사용자가 이미 탈퇴했다면 로그인이 필요한 상태로 본다. */
    private fun find(userId: Long): User = users.findById(userId).orElseThrow { ApiException(ErrorCode.UNAUTHORIZED) }

}
