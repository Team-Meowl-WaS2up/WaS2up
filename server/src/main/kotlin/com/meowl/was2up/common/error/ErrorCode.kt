package com.meowl.was2up.common.error

import org.springframework.http.HttpStatus

/**
 * API 오류 코드(SRS 7.4). 응답의 `code`는 enum 이름 그대로 나간다.
 * 도메인 오류(예: `APPOINTMENT_NOT_FOUND`)는 해당 기능 PR에서 이 enum에 추가한다.
 */
enum class ErrorCode(
    val status: HttpStatus,
    val defaultMessage: String,
) {
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "요청 형식이 올바르지 않습니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "권한이 없습니다."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 자원을 찾을 수 없습니다."),
    CONFLICT(HttpStatus.CONFLICT, "현재 상태와 충돌하는 요청입니다."),
    NICKNAME_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 사용 중인 닉네임입니다."),
    INVITE_CODE_NOT_FOUND(HttpStatus.NOT_FOUND, "초대 링크가 올바르지 않습니다."),
    APPOINTMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "약속을 찾을 수 없습니다."),
    APPOINTMENT_CANCELED(HttpStatus.CONFLICT, "이미 취소된 약속입니다."),
    APPOINTMENT_NOT_DELETABLE(HttpStatus.CONFLICT, "진행 예정인 약속은 삭제할 수 없습니다. 먼저 취소해 주세요."),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "사용자를 찾을 수 없습니다."),
    ALREADY_PARTICIPANT(HttpStatus.CONFLICT, "이미 참여 중인 사용자입니다."),
    PARTICIPANT_NOT_FOUND(HttpStatus.NOT_FOUND, "이 약속의 참여자가 아닙니다."),
    APPOINTMENT_NOT_UPCOMING(HttpStatus.CONFLICT, "진행 예정인 약속에서만 장소를 정할 수 있습니다."),
    RECOMMENDATION_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 순위의 추천 결과가 없습니다."),
    HOST_CANNOT_LEAVE(HttpStatus.CONFLICT, "주선자는 약속에서 나갈 수 없습니다. 약속을 취소해 주세요."),

    /** 예상하지 못한 서버 오류 전용. 서비스 코드에서 직접 던지지 않는다. */
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다."),
}
