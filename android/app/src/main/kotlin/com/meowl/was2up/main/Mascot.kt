package com.meowl.was2up.main

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.meowl.was2up.common.ui.theme.MascotNightTint
import com.meowl.was2up.friend.Friend
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** 좌우로 한 번 갔다 오는 시간. */
private const val WADDLE_MILLIS = 3000

/** 바둥거리는 팔다리가 한 번 바뀌었다 돌아오는 시간. */
private const val STRUGGLE_MILLIS = 260

private val MascotSize = 150.dp
private val Sway = 14.dp
private val Bob = 6.dp
private const val TILT_DEGREES = 7f
private const val STRUGGLE_DEGREES = 6f

/**
 * 좌우로 뒤뚱거리는 친구. 짧게 누르면 다음 친구로 바뀐다.
 * 누르고 있으면 바둥거리며 손가락을 따라오고, 놓으면 제자리로 돌아간다.
 *
 * @param area 친구가 돌아다닐 수 있는 화면 크기(px).
 */
@Composable
fun WaddlingMascot(
    friend: Friend,
    description: String,
    night: Boolean,
    onClick: () -> Unit,
    area: () -> IntSize,
    modifier: Modifier = Modifier,
) {
    var held by remember { mutableStateOf(false) }
    var moved by remember { mutableStateOf(Offset.Zero) }
    var home by remember { mutableStateOf(Rect.Zero) }
    val scope = rememberCoroutineScope()
    val currentOnClick by rememberUpdatedState(onClick)
    // 잡혀 있는 동안에는 뒤뚱거리지 않고, 제자리로 돌아온 뒤 다시 천천히 시작한다.
    val waddle = remember { Animatable(1f) }
    LaunchedEffect(held) {
        if (held) waddle.snapTo(0f) else waddle.animateTo(1f, tween(durationMillis = 400, delayMillis = 300))
    }

    Box(
        modifier
            // 옮기기 전의 자리를 잰다.
            .onGloballyPositioned { home = Rect(it.positionInRoot(), it.size.toSize()) }
            .offset { IntOffset(moved.x.roundToInt(), moved.y.roundToInt()) }
            .size(MascotSize)
            .pointerInput(Unit) {
                var returning: Job? = null
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    returning?.cancel()
                    held = true
                    var travelled = Offset.Zero
                    var upTime = down.uptimeMillis
                    val released = drag(down.id) { change ->
                        val delta = change.positionChange()
                        change.consume()
                        travelled += delta
                        upTime = change.uptimeMillis
                        moved = clampToArea(moved + delta, home, area().width.toFloat())
                    }
                    val upEvent = currentEvent.changes.firstOrNull { it.id == down.id }
                    upEvent?.consume()
                    held = false
                    val pressedFor = (upEvent?.uptimeMillis ?: upTime) - down.uptimeMillis
                    if (released && travelled.getDistance() < viewConfiguration.touchSlop &&
                        pressedFor < viewConfiguration.longPressTimeoutMillis
                    ) {
                        currentOnClick()
                    }
                    returning = scope.launch {
                        animate(
                            typeConverter = Offset.VectorConverter,
                            initialValue = moved,
                            targetValue = Offset.Zero,
                            animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow),
                        ) { value, _ -> moved = value }
                    }
                }
            }
            .semantics(mergeDescendants = true) {
                contentDescription = description
                role = Role.Button
                onClick {
                    currentOnClick()
                    true
                }
            },
    ) {
        if (held) StruggleImages(friend, night) else WaddleImage(friend, night, amount = { waddle.value })
    }
}

private fun nightTint(night: Boolean) = if (night) ColorFilter.tint(MascotNightTint, BlendMode.Modulate) else null

@Composable
private fun WaddleImage(friend: Friend, night: Boolean, amount: () -> Float) {
    val phase by rememberInfiniteTransition(label = "mascot").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(WADDLE_MILLIS, easing = LinearEasing)),
        label = "phase",
    )
    Image(
        painter = painterResource(friend.imageRes),
        contentDescription = null,
        colorFilter = nightTint(night),
        // 매 프레임 바뀌는 값은 그리기 단계에서만 읽어 화면 전체가 다시 짜이지 않게 한다.
        modifier = Modifier.fillMaxSize().graphicsLayer {
            val angle = phase * 2 * PI.toFloat()
            val strength = amount()
            transformOrigin = TransformOrigin(0.5f, 0.95f)
            translationX = -Sway.toPx() * cos(angle) * strength
            translationY = -Bob.toPx() * abs(sin(angle)) * strength
            rotationZ = -TILT_DEGREES * cos(angle) * strength
        },
    )
}

/** '><' 눈으로 팔다리를 바둥거린다. 그림 두 장을 겹쳐 두고 번갈아 보이며 몸을 흔든다. */
@Composable
private fun StruggleImages(friend: Friend, night: Boolean) {
    val phase by rememberInfiniteTransition(label = "struggle").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(STRUGGLE_MILLIS, easing = LinearEasing)),
        label = "phase",
    )
    listOf(friend.grabImageRes.first, friend.grabImageRes.second).forEachIndexed { index, image ->
        Image(
            painter = painterResource(image),
            contentDescription = null,
            colorFilter = nightTint(night),
            modifier = Modifier.fillMaxSize().graphicsLayer {
                alpha = if ((phase < 0.5f) == (index == 0)) 1f else 0f
                rotationZ = STRUGGLE_DEGREES * sin(phase * 2 * PI.toFloat())
            },
        )
    }
}
