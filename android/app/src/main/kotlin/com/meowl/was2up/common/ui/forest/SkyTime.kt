package com.meowl.was2up.common.ui.forest

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import kotlinx.coroutines.delay
import java.time.LocalTime

/** 숲 배경의 시간대. */
enum class SkyTime { DAY, SUNSET, NIGHT }

private val DayStart = LocalTime.of(7, 0)
private val SunsetStart = LocalTime.of(16, 0)
private val NightStart = LocalTime.of(19, 0)

/** 07:00~16:00 낮, 16:00~19:00 노을, 19:00~07:00 밤. */
fun skyAt(time: LocalTime): SkyTime = when {
    time < DayStart || time >= NightStart -> SkyTime.NIGHT
    time < SunsetStart -> SkyTime.DAY
    else -> SkyTime.SUNSET
}

/** 휴대폰 시각에 맞는 하늘. 10초마다 다시 본다. 다크 모드에서는 글자색과 맞게 항상 밤이다. */
@Composable
fun rememberSkyTime(): SkyTime {
    val darkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    var sky by remember { mutableStateOf(skyAt(LocalTime.now())) }
    LaunchedEffect(Unit) {
        while (true) {
            sky = skyAt(LocalTime.now())
            delay(10_000)
        }
    }
    return if (darkTheme) SkyTime.NIGHT else sky
}
