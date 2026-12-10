package com.meowl.was2up.main

import java.time.Duration
import java.time.Instant

/** 약속 시작까지 남은 시간. [started]이면 이미 시작했다(남은 시간은 모두 0). */
data class Countdown(
    val days: Long,
    val hours: Int,
    val minutes: Int,
    val seconds: Int,
    val started: Boolean,
)

/** [now]부터 [startsAt]까지를 일·시·분·초로 나눈다. 초 단위 아래는 버린다. */
fun countdownOf(startsAt: Instant, now: Instant): Countdown {
    val remaining = Duration.between(now, startsAt)
    if (remaining.isZero || remaining.isNegative) return Countdown(0, 0, 0, 0, started = true)
    val total = remaining.seconds
    return Countdown(
        days = total / 86_400,
        hours = ((total % 86_400) / 3_600).toInt(),
        minutes = ((total % 3_600) / 60).toInt(),
        seconds = (total % 60).toInt(),
        started = false,
    )
}
