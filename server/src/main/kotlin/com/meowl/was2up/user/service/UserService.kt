package com.meowl.was2up.user.service

import com.meowl.was2up.common.error.ApiException
import com.meowl.was2up.common.error.ErrorCode
import com.meowl.was2up.user.dto.UpdateProfileRequest
import com.meowl.was2up.user.dto.UserResponse
import com.meowl.was2up.user.dto.UserSearchResponse
import com.meowl.was2up.user.entity.User
import com.meowl.was2up.user.repository.UserRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class UserService(
    private val users: UserRepository,
) {
    @Transactional(readOnly = true)
    fun getMe(userId: Long): UserResponse = UserResponse.from(find(userId))

    /** 닉네임 부분 일치 검색. 최대 [MAX_SEARCH_RESULTS]건, 본인 제외(FR-A-07). */
    @Transactional(readOnly = true)
    fun search(
        userId: Long,
        nickname: String,
    ): List<UserSearchResponse> {
        val query = nickname.trim()
        if (query.isEmpty()) throw ApiException(ErrorCode.INVALID_REQUEST, "검색할 닉네임을 입력해 주세요.")
        return users
            .searchByNickname(userId, query, PageRequest.of(0, MAX_SEARCH_RESULTS))
            .map { UserSearchResponse(id = requireNotNull(it.id), nickname = requireNotNull(it.nickname)) }
    }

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

    /** 회원 탈퇴(FR-U-05). 내가 주선한 약속은 통째로, 다른 약속에서는 내 참여 정보만 사라진다(SRS 10장 8번). */
    @Transactional
    fun deleteMe(userId: Long) {
        find(userId)
        users.deleteCascadingById(userId)
    }

    /** 토큰은 유효한데 사용자가 이미 탈퇴했다면 로그인이 필요한 상태로 본다. */
    private fun find(userId: Long): User = users.findById(userId).orElseThrow { ApiException(ErrorCode.UNAUTHORIZED) }

    private companion object {
        const val MAX_SEARCH_RESULTS = 20
    }
}
