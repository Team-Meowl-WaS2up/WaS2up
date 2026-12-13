package com.meowl.was2up.friend

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.meowl.was2up.common.ui.theme.FriendShadow
import com.meowl.was2up.common.ui.theme.MascotNightTint
import kotlin.math.PI
import kotlin.math.sin

/** 한 번 뛰었다 내려앉는 시간. */
const val HOP_MILLIS = 1300

private val HopHeight = 58.dp
private val BobHeight = 7.dp
private const val BOB_DEGREES = 4f
private const val BOB_MILLIS = 2200

/** 뛰는 동안의 한 순간. [lift]는 땅에서 뜬 정도(0~1), [scaleX]·[scaleY]는 눌리고 늘어난 비율이다. */
data class HopPose(val lift: Float, val scaleX: Float, val scaleY: Float, val degrees: Float)

private val HopKeys = listOf(
    0.00f to HopPose(0f, 1.10f, 0.88f, 0f),
    0.14f to HopPose(0.14f, 0.94f, 1.08f, 0f),
    0.46f to HopPose(1f, 1.00f, 1.02f, 4f),
    0.76f to HopPose(0f, 0.98f, 1.02f, 0f),
    0.86f to HopPose(0f, 1.10f, 0.88f, 0f),
    1.00f to HopPose(0f, 1.10f, 0.88f, 0f),
)

/** [phase](0~1)일 때의 자세. 핵심 자세 사이를 부드럽게 잇는다. */
fun hopPose(phase: Float): HopPose {
    val next = HopKeys.indexOfFirst { it.first >= phase }.coerceAtLeast(1)
    val (fromAt, from) = HopKeys[next - 1]
    val (toAt, to) = HopKeys[next]
    val linear = ((phase - fromAt) / (toAt - fromAt)).coerceIn(0f, 1f)
    val t = linear * linear * (3 - 2 * linear)
    fun mix(a: Float, b: Float) = a + (b - a) * t
    return HopPose(mix(from.lift, to.lift), mix(from.scaleX, to.scaleX), mix(from.scaleY, to.scaleY), mix(from.degrees, to.degrees))
}

@Composable
private fun loopingPhase(millis: Int): State<Float> =
    rememberInfiniteTransition(label = "friend").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(millis, easing = LinearEasing)),
        label = "phase",
    )

/** 밤에는 캐릭터도 장면에 맞춰 살짝 어둡게 한다. */
private fun nightTint(night: Boolean) = if (night) ColorFilter.tint(MascotNightTint, BlendMode.Modulate) else null

/** 제자리에서 까딱거리는 친구. [delay](0~1)로 친구마다 박자를 어긋나게 한다. */
@Composable
fun BobbingFriend(friend: Friend, size: Dp, delay: Float, night: Boolean, modifier: Modifier = Modifier) {
    val phase = loopingPhase(BOB_MILLIS)
    Image(
        painter = painterResource(friend.imageRes),
        contentDescription = null,
        colorFilter = nightTint(night),
        modifier = modifier.size(size).graphicsLayer {
            // 0에서 1로 올랐다가 다시 0으로 내려온다.
            val wave = sin((phase.value + delay) * 2 * PI).toFloat()
            transformOrigin = TransformOrigin(0.5f, 0.95f)
            translationY = -BobHeight.toPx() * (wave + 1) / 2
            rotationZ = BOB_DEGREES * wave
        },
    )
}

/** 폴짝폴짝 뛰는 친구와 그림자. [hopping]이 false면 가만히 서 있는다. */
@Composable
fun HoppingFriend(
    friend: Friend,
    size: Dp,
    delay: Float,
    hopping: Boolean,
    night: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = loopingPhase(HOP_MILLIS)
    fun pose() = if (hopping) hopPose((phase.value + delay) % 1f) else HopPose(0f, 1f, 1f, 0f)

    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val scale = 1.1f - 0.55f * pose().lift
            val width = this.size.width * 0.64f * scale
            val height = this.size.height * 0.13f * scale
            drawOval(
                color = FriendShadow,
                topLeft = Offset((this.size.width - width) / 2, this.size.height * 0.96f - height / 2),
                size = Size(width, height),
                alpha = 1f - 0.55f * pose().lift,
            )
        }
        Image(
            painter = painterResource(friend.imageRes),
            contentDescription = null,
            colorFilter = nightTint(night),
            modifier = Modifier.fillMaxSize().graphicsLayer {
                val now = pose()
                transformOrigin = TransformOrigin(0.5f, 0.94f)
                translationY = -HopHeight.toPx() * now.lift
                scaleX = now.scaleX
                scaleY = now.scaleY
                rotationZ = now.degrees
            },
        )
    }
}
