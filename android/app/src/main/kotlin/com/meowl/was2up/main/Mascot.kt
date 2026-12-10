package com.meowl.was2up.main

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.meowl.was2up.common.ui.theme.MascotNightTint
import com.meowl.was2up.friend.Friend
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** 좌우로 한 번 갔다 오는 시간. */
private const val WADDLE_MILLIS = 3000

private val MascotSize = 150.dp
private val Sway = 14.dp
private val Bob = 6.dp
private const val TILT_DEGREES = 7f

/** 좌우로 뒤뚱거리는 친구. 누르면 다음 친구로 바뀐다. */
@Composable
fun WaddlingMascot(
    friend: Friend,
    description: String,
    night: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val phase by rememberInfiniteTransition(label = "mascot").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(WADDLE_MILLIS, easing = LinearEasing)),
        label = "phase",
    )
    Image(
        painter = painterResource(friend.imageRes),
        contentDescription = description,
        colorFilter = if (night) ColorFilter.tint(MascotNightTint, BlendMode.Modulate) else null,
        modifier = modifier
            .size(MascotSize)
            // 매 프레임 바뀌는 값은 그리기 단계에서만 읽어 화면 전체가 다시 짜이지 않게 한다.
            .graphicsLayer {
                val angle = phase * 2 * PI.toFloat()
                transformOrigin = TransformOrigin(0.5f, 0.95f)
                translationX = -Sway.toPx() * cos(angle)
                translationY = -Bob.toPx() * abs(sin(angle))
                rotationZ = -TILT_DEGREES * cos(angle)
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
    )
}
