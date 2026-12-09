package com.meowl.was2up.settings.domain

import com.meowl.was2up.auth.domain.HomeAddress

/** 설정 화면에 보이는 내 프로필. 프로필 입력 전이면 값이 null이다. */
data class AccountProfile(
    val nickname: String?,
    val home: HomeAddress?,
)

/**
 * 내 계정: 프로필 보기·수정(FR-U-03), 로그아웃(FR-U-04), 회원 탈퇴(FR-U-05).
 * 로그아웃과 탈퇴가 끝나면 세션이 로그아웃 상태가 되고, 앱이 로그인 화면으로 돌아간다.
 */
interface AccountRepository {
    suspend fun getProfile(): AccountProfile

    /** @throws com.meowl.was2up.auth.domain.NicknameTakenException 닉네임이 겹치면 */
    suspend fun updateProfile(nickname: String, home: HomeAddress)

    suspend fun logout()

    /** 되돌릴 수 없다. 주선한 약속은 모두 지워지고, 다른 약속에서는 내 참여 정보만 지워진다. */
    suspend fun withdraw()
}
