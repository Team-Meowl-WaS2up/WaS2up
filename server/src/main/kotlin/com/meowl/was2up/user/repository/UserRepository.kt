package com.meowl.was2up.user.repository

import com.meowl.was2up.user.entity.User
import org.springframework.data.domain.Pageable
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

    fun existsByNickname(nickname: String): Boolean

    /**
     * 닉네임에 [query]가 들어 있는 사용자(대소문자 무시). `locate`를 써서 `%`, `_`를 와일드카드가 아닌 글자로 찾는다.
     * 닉네임이 없는 사용자와 [excludeId] 본인은 뺀다.
     */
    @Query(
        """
        select u from User u
        where u.id <> :excludeId and u.nickname is not null and locate(lower(:query), lower(u.nickname)) > 0
        order by u.nickname asc, u.id asc
        """,
    )
    fun searchByNickname(
        @Param("excludeId") excludeId: Long,
        @Param("query") query: String,
        pageable: Pageable,
    ): List<User>
}
