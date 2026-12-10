package com.meowl.was2up.user.repository

import com.meowl.was2up.user.entity.User
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface UserRepository : JpaRepository<User, Long> {
    /** 주선한 약속과 참여 기록은 DB의 연쇄 삭제(ON DELETE CASCADE)로 함께 지워진다. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from User u where u.id = :id")
    fun deleteCascadingById(
        @Param("id") id: Long,
    )

    fun findByKakaoId(kakaoId: Long): User?

    fun existsByEmailIgnoreCase(email: String): Boolean

    fun findByEmailIgnoreCase(email: String): User?
}
