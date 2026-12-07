package com.meowl.was2up.user.service

import com.meowl.was2up.common.error.ApiException
import com.meowl.was2up.common.error.ErrorCode
import com.meowl.was2up.user.dto.UpdateProfileRequest
import com.meowl.was2up.user.dto.UserResponse
import com.meowl.was2up.user.entity.User
import com.meowl.was2up.user.repository.UserRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class UserService(
    private val users: UserRepository,
) {
    @Transactional(readOnly = true)
    fun getMe(userId: Long): UserResponse = UserResponse.from(find(userId))

    @Transactional
    fun updateMe(
        userId: Long,
        request: UpdateProfileRequest,
    ): UserResponse {
        val user = find(userId)
        val nickname = request.nickname.trim()
        if (nickname != user.nickname && users.existsByNickname(nickname)) {
            throw ApiException(ErrorCode.NICKNAME_ALREADY_EXISTS)
        }
        user.nickname = nickname
        user.homeAddress = request.homeAddress.trim()
        user.homeLat = request.homeLat
        user.homeLng = request.homeLng
        try {
            users.saveAndFlush(user)
        } catch (e: DataIntegrityViolationException) {
            // 위의 중복 검사와 저장 사이에 다른 사람이 같은 닉네임을 먼저 저장했다.
            throw ApiException(ErrorCode.NICKNAME_ALREADY_EXISTS)
        }
        return UserResponse.from(user)
    }

    /** 토큰은 유효한데 사용자가 이미 탈퇴했다면 로그인이 필요한 상태로 본다. */
    private fun find(userId: Long): User = users.findById(userId).orElseThrow { ApiException(ErrorCode.UNAUTHORIZED) }
}
