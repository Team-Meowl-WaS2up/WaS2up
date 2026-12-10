package com.meowl.was2up.common.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.meowl.was2up.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 앱은 시각을 서울 시간으로 보인다(conventions 3절). */
val DisplayZone: ZoneId = ZoneId.of("Asia/Seoul")

/** 약속 시각 표시 문자열. 예: "12월 14일 (일) 오후 7:00" */
@Composable
fun rememberDateTimeText(instant: Instant): String {
    val pattern = stringResource(R.string.common_datetime_format)
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(pattern, locale) { DateTimeFormatter.ofPattern(pattern, locale) }
    return remember(instant, formatter) { formatter.format(instant.atZone(DisplayZone)) }
}

/** 시각만 보이는 문자열. 예: "오후 7:30" */
@Composable
fun rememberTimeText(instant: Instant): String {
    val pattern = stringResource(R.string.appointment_time_format)
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(pattern, locale) { DateTimeFormatter.ofPattern(pattern, locale) }
    return remember(instant, formatter) { formatter.format(instant.atZone(DisplayZone)) }
}
