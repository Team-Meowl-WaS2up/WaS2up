package com.meowl.was2up.appointment.domain

/** 초대할 때 보이는 다른 사용자. 서버는 프로필(닉네임)을 입력한 사용자만 돌려준다. */
data class UserSummary(
    val id: Long,
    val nickname: String,
)

/**
 * 친구 찾기·초대·내보내기·나가기(FR-A-07). 주선자만 초대하고 남을 내보낼 수 있고, 참여자는 본인만 나갈 수 있다.
 * 실패는 [com.meowl.was2up.common.network.AppError]로 던진다. 서버 오류 코드는 [ParticipantErrorCode]에 있다.
 */
interface ParticipantRepository {
    /** 이메일이 정확히 같은 사용자를 찾는다(대소문자 무시). 나와 없는 이메일은 빈 목록이다. 매개변수 이름은 옛 닉네임 검색에서 왔다. */
    suspend fun searchUsers(nickname: String): List<UserSummary>

    /** 초대 링크의 코드로 약속에 들어와 그 약속 ID를 돌려준다. 이미 참여 중이어도 성공이다. */
    suspend fun joinByCode(code: String): Long

    /** 초대한 뒤의 약속 상세를 돌려준다. */
    suspend fun invite(appointmentId: Long, userId: Long): AppointmentDetail

    /** 주선자가 [userId]를 내보내거나, 참여자가 자기 ID로 약속에서 나간다. */
    suspend fun removeParticipant(appointmentId: Long, userId: Long)
}

/** 초대 화면이 구분해 안내하는 서버 오류 코드(SRS 7.4). */
object ParticipantErrorCode {
    const val ALREADY_PARTICIPANT = "ALREADY_PARTICIPANT"
    const val USER_NOT_FOUND = "USER_NOT_FOUND"
    const val PARTICIPANT_NOT_FOUND = "PARTICIPANT_NOT_FOUND"
    const val HOST_CANNOT_LEAVE = "HOST_CANNOT_LEAVE"
    const val INVITE_CODE_NOT_FOUND = "INVITE_CODE_NOT_FOUND"
}
