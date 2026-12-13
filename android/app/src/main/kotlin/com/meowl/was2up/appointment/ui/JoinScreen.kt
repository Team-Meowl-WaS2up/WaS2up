package com.meowl.was2up.appointment.ui

import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowl.was2up.R
import com.meowl.was2up.common.ui.StickerCard
import com.meowl.was2up.common.ui.Was2upTopBar
import com.meowl.was2up.common.ui.forest.ForestScreen
import com.meowl.was2up.common.ui.forest.LocalForestSky
import com.meowl.was2up.common.ui.forest.SkyTime
import com.meowl.was2up.common.ui.theme.Dimens
import com.meowl.was2up.friend.Friend
import com.meowl.was2up.friend.HOP_MILLIS
import com.meowl.was2up.friend.HoppingFriend
import com.meowl.was2up.friend.LocalFriendSelection
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/** 들어가기가 바로 끝나도 친구들이 한 번은 뛰는 모습이 보이게 하는 최소 시간. */
private const val MIN_SHOWN_MILLIS = HOP_MILLIS.toLong()

/** 초대 링크로 열린 화면. 들어가는 동안 안내하고, 성공하면 약속 상세로 보낸다. */
@Composable
fun JoinScreen(
    onJoined: (Long) -> Unit,
    onClose: () -> Unit,
    viewModel: JoinViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val shownAt = remember { SystemClock.uptimeMillis() }
    (state as? JoinUiState.Joined)?.let { joined ->
        LaunchedEffect(joined.appointmentId) {
            delay(MIN_SHOWN_MILLIS - (SystemClock.uptimeMillis() - shownAt))
            onJoined(joined.appointmentId)
        }
    }
    JoinContent(state, onRetry = viewModel::join, onClose = onClose)
}

@Composable
fun JoinContent(state: JoinUiState, onRetry: () -> Unit, onClose: () -> Unit) {
    val failed = state as? JoinUiState.Failed
    ForestScreen {
        val night = LocalForestSky.current == SkyTime.NIGHT
        Scaffold(
            containerColor = Color.Transparent,
            topBar = { Was2upTopBar(title = stringResource(R.string.join_title)) },
        ) { innerPadding ->
            BoxWithConstraints(Modifier.fillMaxSize().padding(innerPadding)) {
                val screenHeight = maxHeight
                // 작은 화면이나 큰 글자에서도 버튼까지 닿을 수 있게 스크롤한다.
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    Column(
                        modifier = Modifier.fillMaxWidth().heightIn(min = screenHeight),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Spacer(Modifier.weight(1f))
                        JoinCard(failed?.messageRes, onRetry, onClose)
                        Spacer(Modifier.weight(1f))
                        FriendStage(hopping = failed == null, night = night)
                    }
                }
            }
        }
    }
}

/** 진행 중이면 안내를, 실패하면 이유([errorRes])와 다시 시도 버튼을 보인다. */
@Composable
private fun JoinCard(@StringRes errorRes: Int?, onRetry: () -> Unit, onClose: () -> Unit) {
    StickerCard(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.SpacingXl)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Dimens.SpacingLg),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpacingMd),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (errorRes == null) {
                LoadingDots()
                Text(stringResource(R.string.join_loading), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Text(
                    stringResource(R.string.join_loading_sub),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            } else {
                Text(stringResource(errorRes), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                val buttonModifier = Modifier.fillMaxWidth().heightIn(min = Dimens.MinTouchTarget)
                Button(onClick = onRetry, modifier = buttonModifier) { Text(stringResource(R.string.common_retry)) }
                OutlinedButton(onClick = onClose, modifier = buttonModifier) { Text(stringResource(R.string.join_go_home)) }
            }
        }
    }
}

/** 차례로 통통 튀는 점 3개. */
@Composable
private fun LoadingDots() {
    val phase by rememberInfiniteTransition(label = "dots").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing)),
        label = "phase",
    )
    val colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.secondary)
    Canvas(Modifier.size(width = 46.dp, height = 18.dp)) {
        colors.forEachIndexed { index, color ->
            val up = sin((phase - index * 0.15f) * 2 * PI).toFloat().coerceAtLeast(0f)
            drawCircle(
                color = color,
                radius = 5.dp.toPx(),
                center = Offset((5 + index * 18).dp.toPx(), size.height - 5.dp.toPx() - 7.dp.toPx() * up),
                alpha = 0.4f + 0.6f * up,
            )
        }
    }
}

/** 친구 한 명의 자리. [x]는 화면 폭을 390으로 본 왼쪽 위치, [bottom]은 무대 바닥에서의 높이다. */
private class Spot(val x: Int, val bottom: Int, val size: Int, val delay: Float)

// 앞줄 가운데가 첫 번째다. 뒤쪽 친구를 먼저 그려야 앞 친구가 위에 온다.
private val Spots = listOf(
    Spot(x = 132, bottom = 16, size = 126, delay = 0f),
    Spot(x = 264, bottom = 32, size = 108, delay = 0.2f),
    Spot(x = 18, bottom = 32, size = 108, delay = 0.6f),
    Spot(x = 62, bottom = 132, size = 82, delay = 0.8f),
    Spot(x = 246, bottom = 132, size = 82, delay = 0.4f),
)

/** 숲길에서 뛰어노는 친구들. 가운데는 내가 고른 친구다. */
@Composable
private fun FriendStage(hopping: Boolean, night: Boolean) {
    val selected = LocalFriendSelection.current.friend
    val others = listOf(Friend.SQUIRREL, Friend.FROG, Friend.OWL, Friend.BEAR, Friend.CAT).filter { it != selected }
    val friends = listOf(selected) + others.take(Spots.size - 1)
    val height = 230.dp
    BoxWithConstraints(Modifier.fillMaxWidth().height(height)) {
        val unit = maxWidth / 390
        friends.zip(Spots).reversed().forEach { (friend, spot) ->
            val size = unit * spot.size.toFloat()
            HoppingFriend(
                friend = friend,
                size = size,
                delay = spot.delay,
                hopping = hopping,
                night = night,
                modifier = Modifier.offset(x = unit * spot.x.toFloat(), y = height - spot.bottom.dp - size),
            )
        }
    }
}
