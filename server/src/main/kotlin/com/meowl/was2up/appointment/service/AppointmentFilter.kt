package com.meowl.was2up.appointment.service

import com.meowl.was2up.common.error.ApiException
import com.meowl.was2up.common.error.ErrorCode

/** 목록 쿼리 파라미터 `filter`. 대소문자는 구분하지 않는다. */
enum class AppointmentFilter {
    UPCOMING,
    PAST,
    ;

    companion object {
        fun from(value: String): AppointmentFilter =
            entries.firstOrNull { it.name.equals(value.trim(), ignoreCase = true) }
                ?: throw ApiException(ErrorCode.INVALID_REQUEST, "filter는 upcoming 또는 past여야 합니다.")
    }
}
