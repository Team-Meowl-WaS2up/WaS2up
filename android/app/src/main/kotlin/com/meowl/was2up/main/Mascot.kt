package com.meowl.was2up.main

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** 한쪽 끝에서 반대쪽 끝까지 걷는 데 걸리는 시간. 3초마다 방향을 바꾼다. */
private const val WALK_MILLIS = 3000

/** 걸음마다 뒤뚱거리는 한 번의 주기. */
private const val WADDLE_MILLIS = 450

private val MascotSize = 120.dp
private val WalkRange = 56.dp

private val BodyColor = Color(0xFF8A6B4A)
private val BellyColor = Color(0xFFF2E3C6)
private val BeakColor = Color(0xFFF2994A)
private val EyeWhite = Color(0xFFFFFFFF)
private val Pupil = Color(0xFF3A2A1A)

/**
 * 양옆으로 뒤뚱뒤뚱 걷는 부엉이(프로토타입). 3초마다 방향을 바꾸고, 가는 쪽을 바라본다.
 * 상세 디자인이 정해지면 그림만 바꾸면 되도록 움직임과 그림을 나눠 뒀다.
 */
@Composable
fun WaddlingMascot(description: String, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "mascot")
    // 0→1이 한 바퀴. 앞 절반은 오른쪽으로, 뒤 절반은 왼쪽으로 걷는다.
    val lap = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(WALK_MILLIS * 2, easing = LinearEasing)),
        label = "lap",
    )
    val tilt = transition.animateFloat(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(tween(WADDLE_MILLIS, easing = LinearEasing), RepeatMode.Reverse),
        label = "tilt",
    )
    Box(
        modifier
            .fillMaxWidth()
            .height(MascotSize + 16.dp)
            .clipToBounds()
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier
                .size(MascotSize)
                // 매 프레임 바뀌는 값은 그리기 단계에서만 읽어 화면 전체가 다시 짜이지 않게 한다.
                .graphicsLayer {
                    val p = lap.value
                    val rightward = p < 0.5f
                    val triangle = if (rightward) p * 2 else (1 - p) * 2
                    translationX = WalkRange.toPx() * (triangle * 2 - 1)
                    rotationZ = tilt.value
                    scaleX = if (rightward) 1f else -1f
                },
        ) { drawOwl() }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawOwl() {
    val w = size.width
    val h = size.height
    // 귀 깃털
    val ears = Path().apply {
        moveTo(w * 0.18f, h * 0.30f); lineTo(w * 0.22f, h * 0.06f); lineTo(w * 0.42f, h * 0.22f); close()
        moveTo(w * 0.82f, h * 0.30f); lineTo(w * 0.78f, h * 0.06f); lineTo(w * 0.58f, h * 0.22f); close()
    }
    drawPath(ears, BodyColor)
    // 몸통과 배
    drawOval(BodyColor, topLeft = Offset(w * 0.10f, h * 0.14f), size = Size(w * 0.80f, h * 0.78f))
    drawOval(BellyColor, topLeft = Offset(w * 0.28f, h * 0.50f), size = Size(w * 0.44f, h * 0.38f))
    // 눈
    for (cx in listOf(0.35f, 0.65f)) {
        drawCircle(EyeWhite, radius = w * 0.13f, center = Offset(w * cx, h * 0.38f))
        drawCircle(Pupil, radius = w * 0.06f, center = Offset(w * (cx + 0.02f), h * 0.39f))
    }
    // 부리
    val beak = Path().apply {
        moveTo(w * 0.45f, h * 0.46f); lineTo(w * 0.55f, h * 0.46f); lineTo(w * 0.50f, h * 0.56f); close()
    }
    drawPath(beak, BeakColor)
    // 발
    drawOval(BeakColor, topLeft = Offset(w * 0.28f, h * 0.90f), size = Size(w * 0.18f, h * 0.08f))
    drawOval(BeakColor, topLeft = Offset(w * 0.54f, h * 0.90f), size = Size(w * 0.18f, h * 0.08f))
}
