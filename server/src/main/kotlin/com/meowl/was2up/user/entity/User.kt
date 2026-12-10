package com.meowl.was2up.user.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "users")
class User(
    @Column(name = "kakao_id", nullable = false, unique = true)
    var kakaoId: Long,
    /** 프로필 입력 전에는 null이다. 다른 사람과 같아도 된다(초대는 이메일로 찾는다). */
    @Column(length = 50)
    var nickname: String? = null,
    /** 카카오 계정 이메일. 카카오가 주지 않았으면 null이다. 대소문자 무시하고 유일하다. */
    @Column(length = 255)
    var email: String? = null,
    @Column(name = "home_address")
    var homeAddress: String? = null,
    @Column(name = "home_lat")
    var homeLat: Double? = null,
    @Column(name = "home_lng")
    var homeLng: Double? = null,
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now(),
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
}
