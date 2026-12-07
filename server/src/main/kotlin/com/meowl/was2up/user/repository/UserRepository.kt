package com.meowl.was2up.user.repository

import com.meowl.was2up.user.entity.User
import org.springframework.data.jpa.repository.JpaRepository

interface UserRepository : JpaRepository<User, Long> {
    fun findByKakaoId(kakaoId: Long): User?

    fun existsByNickname(nickname: String): Boolean
}
