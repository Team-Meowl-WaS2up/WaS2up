package com.meowl.was2up.common.ui.forest

import android.app.Activity
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.meowl.was2up.R
import com.meowl.was2up.common.ui.theme.ForestDayGradient
import com.meowl.was2up.common.ui.theme.ForestNightGradient
import com.meowl.was2up.common.ui.theme.ForestNightTitle
import com.meowl.was2up.common.ui.theme.ForestSunsetGradient
import com.meowl.was2up.common.ui.theme.ForestTitle

/** 지금 숲 배경 위에 그리는 중이면 그 시간대, 아니면 null. 상단 바와 상태 문구가 이 값을 보고 모양을 바꾼다. */
val LocalForestSky = staticCompositionLocalOf<SkyTime?> { null }

/** 하늘 위에 바로 쓰는 제목색. */
fun SkyTime.titleColor(): Color = if (this == SkyTime.NIGHT) ForestNightTitle else ForestTitle

/**
 * 약속 목록·상세·만들기 화면의 숲 배경. 위 모서리의 나뭇잎과 아래 숲길만 두고 가운데는 비워 둔다.
 * 안쪽 Scaffold는 `containerColor = Color.Transparent`로 둬야 배경이 보인다.
 */
@Composable
fun ForestScreen(content: @Composable () -> Unit) {
    val sky = rememberSkyTime()
    StatusBarIcons(dark = sky != SkyTime.NIGHT)
    Box(Modifier.fillMaxSize()) {
        ForestBackground(sky)
        CompositionLocalProvider(LocalForestSky provides sky, content = content)
    }
}

/**
 * 지금 떠 있는 숲 화면들이 원하는 아이콘 색. 화면을 옮길 때는 새 화면이 먼저 그려지고 이전 화면이 나중에 사라지므로,
 * 마지막에 요청한 값을 쓰고 모두 사라졌을 때만 테마 기본값으로 돌린다.
 */
private val statusBarRequests = mutableListOf<StatusBarRequest>()

private class StatusBarRequest(val dark: Boolean)

/** 상태 표시줄 아이콘이 하늘색에 묻히지 않게 맞춘다. */
@Composable
fun StatusBarIcons(dark: Boolean) {
    val view = LocalView.current
    val lightTheme = MaterialTheme.colorScheme.background.luminance() >= 0.5f
    DisposableEffect(dark, lightTheme) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val request = StatusBarRequest(dark)
        statusBarRequests.add(request)
        controller?.isAppearanceLightStatusBars = dark
        onDispose {
            statusBarRequests.remove(request)
            controller?.isAppearanceLightStatusBars = statusBarRequests.lastOrNull()?.dark ?: lightTheme
        }
    }
}

@Composable
private fun BoxScope.ForestBackground(sky: SkyTime) {
    val (gradient, strip, leaf) = when (sky) {
        SkyTime.DAY -> Triple(ForestDayGradient, R.drawable.forest_strip_day, R.drawable.forest_leaf_day)
        SkyTime.SUNSET -> Triple(ForestSunsetGradient, R.drawable.forest_strip_sunset, R.drawable.forest_leaf_sunset)
        SkyTime.NIGHT -> Triple(ForestNightGradient, R.drawable.forest_strip_night, R.drawable.forest_leaf_night)
    }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(gradient)))
    if (sky == SkyTime.NIGHT) ForestStars()

    val sway by rememberInfiniteTransition(label = "leaves").animateFloat(
        initialValue = -2f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(tween(2100, easing = LinearEasing), RepeatMode.Reverse),
        label = "sway",
    )
    // 왼쪽 위 나뭇잎 그림 하나를 좌우로 뒤집어 양쪽에 쓴다.
    for (mirrored in listOf(false, true)) {
        Image(
            painter = painterResource(leaf),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(if (mirrored) Alignment.TopEnd else Alignment.TopStart)
                .fillMaxWidth(0.24f)
                .aspectRatio(176f / 172f)
                .graphicsLayer {
                    scaleX = if (mirrored) -1f else 1f
                    transformOrigin = TransformOrigin(0f, 0f)
                    // 뒤집으면 원점이 반대쪽에 놓이므로 제자리로 옮긴다.
                    if (mirrored) translationX = size.width
                    rotationZ = if (mirrored) -sway else sway
                },
        )
    }
    Image(
        painter = painterResource(strip),
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .aspectRatio(780f / 440f),
    )
}

/** 밤하늘의 별. */
@Composable
fun ForestStars() {
    Canvas(Modifier.fillMaxSize()) {
        // 위치가 매번 같도록 정해진 식으로 흩뿌린다.
        repeat(38) { i ->
            val x = (i * 137 % 360 + 15) / 390f * size.width
            val y = (i * 89 % 290 + 8) / 844f * size.height
            drawCircle(ForestNightTitle, radius = 1.dp.toPx(), center = Offset(x, y), alpha = 0.35f + i % 7 * 0.09f)
        }
    }
}
