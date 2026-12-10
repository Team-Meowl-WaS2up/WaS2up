package com.meowl.was2up.main

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.meowl.was2up.R
import com.meowl.was2up.common.ui.forest.SkyTime
import com.meowl.was2up.common.ui.theme.FireflyGlow
import com.meowl.was2up.common.ui.theme.FlowerCenter
import com.meowl.was2up.common.ui.theme.GrassDark
import com.meowl.was2up.common.ui.theme.GrassLight
import com.meowl.was2up.common.ui.theme.GrassMid
import com.meowl.was2up.common.ui.theme.HomeSkyTopNight
import com.meowl.was2up.common.ui.theme.PetalPink
import com.meowl.was2up.common.ui.theme.PetalWhite
import com.meowl.was2up.common.ui.theme.PetalYellow
import kotlin.math.PI
import kotlin.math.sin

// 장면 그림(home_scene_*)의 크기. 아래 좌표는 모두 이 그림의 픽셀이다.
private const val SCENE_W = 780f
private const val SCENE_H = 1160f

/** 장면에서 오려 낸 덤불·나무 조각. [left]~[bottom]은 놓일 자리, [pivotX]·[pivotY]는 흔들릴 때의 중심이다. */
private class Piece(val left: Int, val top: Int, val right: Int, val bottom: Int, val pivotX: Int, val pivotY: Int) {
    val origin get() = TransformOrigin((pivotX - left).toFloat() / (right - left), (pivotY - top).toFloat() / (bottom - top))
}

private val TreeLeft = Piece(0, 213, 196, 544, 34, 536)
private val TreeRight = Piece(708, 302, 780, 559, 776, 560)
private val BushLeft = Piece(18, 641, 205, 817, 112, 808)
private val BushRight = Piece(575, 641, 762, 817, 668, 808)
private val Mailbox = Piece(96, 723, 209, 892, 150, 890)

private class SceneImages(
    @param:DrawableRes val scene: Int,
    @param:DrawableRes val treeLeft: Int,
    @param:DrawableRes val treeRight: Int,
    @param:DrawableRes val bushLeft: Int,
    @param:DrawableRes val bushRight: Int,
    @param:DrawableRes val mailbox: Int,
)

private fun imagesFor(sky: SkyTime) = when (sky) {
    SkyTime.DAY -> SceneImages(
        R.drawable.home_scene_day, R.drawable.home_tree_left_day, R.drawable.home_tree_right_day,
        R.drawable.home_bush_left_day, R.drawable.home_bush_right_day, R.drawable.home_mailbox_day,
    )
    SkyTime.SUNSET -> SceneImages(
        R.drawable.home_scene_sunset, R.drawable.home_tree_left_sunset, R.drawable.home_tree_right_sunset,
        R.drawable.home_bush_left_sunset, R.drawable.home_bush_right_sunset, R.drawable.home_mailbox_sunset,
    )
    SkyTime.NIGHT -> SceneImages(
        R.drawable.home_scene_night, R.drawable.home_tree_left_night, R.drawable.home_tree_right_night,
        R.drawable.home_bush_left_night, R.drawable.home_bush_right_night, R.drawable.home_mailbox_night,
    )
}

/** 메인 화면의 숲속 오두막. 나무·덤불·풀이 살랑거리고 밤에는 반딧불이 난다. 가로를 꽉 채우고 비율을 지킨다. */
@Composable
fun HomeScene(sky: SkyTime, modifier: Modifier = Modifier) {
    val images = imagesFor(sky)
    val transition = rememberInfiniteTransition(label = "scene")
    val sway = transition.phase(3200, "sway")
    val grass = transition.phase(2400, "grass")
    val drift = transition.phase(7000, "drift")

    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(SCENE_W / SCENE_H)) {
        val unit = maxWidth / SCENE_W
        Image(painterResource(images.scene), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())

        @Composable
        fun Layer(@DrawableRes res: Int, piece: Piece, degrees: Float, delay: Float) {
            Image(
                painter = painterResource(res),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .offset(unit * piece.left.toFloat(), unit * piece.top.toFloat())
                    .size(unit * (piece.right - piece.left).toFloat(), unit * (piece.bottom - piece.top).toFloat())
                    .graphicsLayer {
                        transformOrigin = piece.origin
                        rotationZ = degrees * wave(sway.value, delay)
                    },
            )
        }
        Layer(images.treeLeft, TreeLeft, 1.4f, 0f)
        Layer(images.treeRight, TreeRight, 1.4f, 0.4f)
        Layer(images.bushLeft, BushLeft, 1.4f, 0.2f)
        Layer(images.mailbox, Mailbox, 0f, 0f)
        Layer(images.bushRight, BushRight, 1.4f, 0.65f)

        Canvas(Modifier.fillMaxSize()) {
            // 아래 좌표는 디자인 시안(390×580) 기준이다.
            scale(size.width / 390f, pivot = Offset.Zero) {
                val night = sky == SkyTime.NIGHT
                Tufts.forEachIndexed { i, (x, y, k) -> tuft(x, y, k, 9f * wave(grass.value, i * 0.37f), night) }
                Flowers.forEachIndexed { i, flower -> flower(flower, 8f * wave(grass.value, i * 0.53f), night) }
                FallingLeaves.forEachIndexed { i, start -> fallingLeaf(start, (drift.value + i * 0.34f) % 1f, night) }
                if (night) Fireflies.forEachIndexed { i, at -> firefly(at, (drift.value * 2 + i * 0.17f) % 1f) }
            }
        }
    }
}

@Composable
private fun androidx.compose.animation.core.InfiniteTransition.phase(millis: Int, label: String): State<Float> =
    animateFloat(0f, 1f, infiniteRepeatable(tween(millis, easing = LinearEasing)), label = label)

/** 0~1의 [phase]를 -1~1로 오가는 값으로 바꾼다. */
private fun wave(phase: Float, delay: Float): Float = sin((phase + delay) * 2 * PI).toFloat()

private val Tufts = listOf(
    Triple(14f, 440f, 1.1f), Triple(52f, 452f, 0.8f), Triple(104f, 436f, 0.7f), Triple(26f, 492f, 1.2f), Triple(88f, 478f, 0.9f),
    Triple(122f, 512f, 1.0f), Triple(58f, 540f, 1.35f), Triple(10f, 545f, 1.5f), Triple(300f, 446f, 0.8f), Triple(372f, 442f, 1.1f),
    Triple(282f, 505f, 1.0f), Triple(338f, 520f, 1.25f), Triple(380f, 500f, 0.9f), Triple(300f, 546f, 1.3f), Triple(368f, 548f, 1.5f),
    Triple(112f, 548f, 1.1f), Triple(262f, 540f, 0.9f),
)

private val Flowers = listOf(
    Triple(40f, 520f, PetalWhite), Triple(76f, 508f, PetalYellow), Triple(98f, 530f, PetalPink), Triple(356f, 486f, PetalPink),
    Triple(318f, 540f, PetalWhite), Triple(284f, 530f, PetalYellow), Triple(22f, 466f, PetalPink),
)

private val FallingLeaves = listOf(Offset(52f, 210f), Offset(24f, 236f), Offset(350f, 190f))

private val Fireflies = listOf(
    Offset(46f, 430f), Offset(112f, 372f), Offset(292f, 452f), Offset(352f, 380f), Offset(74f, 500f), Offset(330f, 514f),
)

/** 밤에는 장면에 묻히게 어둡게 한다. */
private fun Color.at(night: Boolean) = if (night) lerp(this, HomeSkyTopNight, 0.55f) else this

private fun DrawScope.tuft(x: Float, y: Float, k: Float, degrees: Float, night: Boolean) {
    rotate(degrees, pivot = Offset(x, y)) {
        // (밑동 위치, 끝 휨, 높이)
        for ((blade, color) in listOf(
            Triple(-5f, -6f, 13f) to GrassDark, Triple(5f, 7f, 12f) to GrassDark,
            Triple(-2f, -2f, 18f) to GrassMid, Triple(3f, 3f, 16f) to GrassMid, Triple(0f, 1f, 21f) to GrassLight,
        )) {
            val (dx, tip, height) = blade
            val path = Path().apply {
                moveTo(x + (dx - 2.6f) * k, y)
                quadraticTo(x + (dx + tip * 0.3f) * k, y - height * 0.65f * k, x + (dx + tip) * k, y - height * k)
                quadraticTo(x + (dx + tip * 0.4f + 2f) * k, y - height * 0.5f * k, x + (dx + 2.6f) * k, y)
                close()
            }
            drawPath(path, color.at(night))
        }
    }
}

private fun DrawScope.flower(flower: Triple<Float, Float, Color>, degrees: Float, night: Boolean) {
    val (x, y, petal) = flower
    rotate(degrees, pivot = Offset(x, y)) {
        drawLine(GrassDark.at(night), Offset(x, y), Offset(x, y - 14f), strokeWidth = 2.2f)
        val head = Offset(x, y - 14f)
        for (i in 0 until 5) {
            rotate(i * 72f, pivot = head) { drawOval(petal.at(night), Offset(x - 3f, y - 23.5f), Size(6f, 9f)) }
        }
        drawCircle(FlowerCenter.at(night), 3.2f, head)
    }
}

private fun DrawScope.fallingLeaf(start: Offset, progress: Float, night: Boolean) {
    val x = start.x + 26f * sin(progress * 3 * PI).toFloat()
    val y = start.y + 240f * progress
    val alpha = (minOf(progress, 1f - progress) * 8f).coerceIn(0f, 1f)
    rotate(400f * progress, pivot = Offset(x, y)) {
        drawOval(GrassMid.at(night), Offset(x - 5.5f, y - 3f), Size(11f, 6f), alpha = alpha)
    }
}

private fun DrawScope.firefly(at: Offset, progress: Float) {
    val center = Offset(at.x + 12f * wave(progress, 0f), at.y + 12f * wave(progress, 0.25f))
    val alpha = 0.55f + 0.45f * wave(progress * 2, 0f)
    drawCircle(FireflyGlow, 7f, center, alpha = alpha * 0.3f)
    drawCircle(FireflyGlow, 2.5f, center, alpha = alpha)
}
