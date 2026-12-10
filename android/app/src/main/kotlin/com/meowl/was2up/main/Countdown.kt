package com.meowl.was2up.main

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * 오늘부터 약속 날짜까지 남은 날수(달력 기준). 오늘이면 0, 내일이면 1이다.
 * 24시간 단위가 아니라 날짜로 세서, 오늘 밤 약속은 "D-Day", 내일 아침 약속은 "D-1"로 보인다.
 */
fun daysUntil(startsAt: Instant, now: Instant, zone: ZoneId): Long =
    ChronoUnit.DAYS.between(now.atZone(zone).toLocalDate(), startsAt.atZone(zone).toLocalDate())

/** 약속 시각이 이미 지났는지. */
fun hasStarted(startsAt: Instant, now: Instant): Boolean = !startsAt.isAfter(now)

/** 약속까지 남은 시간. [days]는 24시간 단위라 달력 기준 D-day와 다를 수 있다. */
data class Remaining(val days: Long, val hours: Int, val minutes: Int, val seconds: Int)

/** 남은 시간을 일·시·분·초로 나눈다. 이미 지났으면 모두 0이다. */
fun remainingUntil(startsAt: Instant, now: Instant): Remaining {
    val total = Duration.between(now, startsAt).seconds.coerceAtLeast(0)
    return Remaining(
        days = total / 86_400,
        hours = (total / 3_600 % 24).toInt(),
        minutes = (total / 60 % 60).toInt(),
        seconds = (total % 60).toInt(),
    )
}
