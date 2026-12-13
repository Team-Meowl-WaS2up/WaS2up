package com.meowl.was2up.auth.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowl.was2up.R
import com.meowl.was2up.common.ui.forest.ForestStars
import com.meowl.was2up.common.ui.forest.SkyTime
import com.meowl.was2up.common.ui.forest.StatusBarIcons
import com.meowl.was2up.common.ui.forest.rememberSkyTime
import com.meowl.was2up.common.ui.theme.Dimens
import com.meowl.was2up.common.ui.theme.HomeSkyTopDay
import com.meowl.was2up.common.ui.theme.HomeSkyTopNight
import com.meowl.was2up.common.ui.theme.HomeSkyTopSunset
import com.meowl.was2up.common.ui.theme.Was2upTheme
import com.meowl.was2up.friend.BobbingFriend
import com.meowl.was2up.friend.Friend
import com.meowl.was2up.main.HomeScene

/** 아래 패널의 둥근 모서리 뒤로 장면이 비치도록 겹치는 높이. */
private val PanelOverlap = 36.dp

/** 장면 윗변이 하늘색 바탕과 경계 없이 이어지도록 흐리게 덮는 높이. */
private val SceneTopFade = 72.dp

private val LogoMaxWidth = 360.dp

@Composable
fun LoginScreen(
    onNavigate: (LoginDestination) -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.destination) {
        state.destination?.let {
            onNavigate(it)
            viewModel.onNavigated()
        }
    }
    LoginContent(state = state, onLoginClick = viewModel::login)
}

/** SCR-01 로그인: 숲속 오두막 앞의 제목 로고, 앱 소개와 카카오 로그인 버튼. */
@Composable
fun LoginContent(state: LoginUiState, onLoginClick: () -> Unit) {
    val sky = rememberSkyTime()
    val night = sky == SkyTime.NIGHT
    var panelHeight by remember { mutableIntStateOf(0) }
    StatusBarIcons(dark = !night)

    val skyTop = when (sky) {
        SkyTime.DAY -> HomeSkyTopDay
        SkyTime.SUNSET -> HomeSkyTopSunset
        SkyTime.NIGHT -> HomeSkyTopNight
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(skyTop).clipToBounds()) {
        val screenHeight = maxHeight
        val panelDp = with(LocalDensity.current) { panelHeight.toDp() }
        // 장면의 아랫변을 패널 윗변에 맞춘다. 짧은 화면에서는 하늘 쪽이 위로 잘린다.
        Box(
            Modifier
                .fillMaxSize()
                .padding(bottom = (panelDp - PanelOverlap).coerceIn(0.dp, screenHeight))
                .wrapContentHeight(Alignment.Bottom, unbounded = true),
        ) {
            HomeScene(sky)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(SceneTopFade)
                    .background(Brush.verticalGradient(listOf(skyTop, skyTop.copy(alpha = 0f)))),
            )
        }
        if (night) ForestStars()

        // 글자를 크게 키워도 버튼까지 닿을 수 있게 전체를 스크롤한다.
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(min = screenHeight),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TitleLogo(Modifier.statusBarsPadding().padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpacingLg))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DoorFriends(night)
                    LoginPanel(state, onLoginClick, Modifier.onSizeChanged { panelHeight = it.height })
                }
            }
        }
    }
}

/** 둥실거리는 제목 로고. 팻말 글자가 언어마다 달라 그림도 언어별로 있다. */
@Composable
private fun TitleLogo(modifier: Modifier = Modifier) {
    val float by rememberInfiniteTransition(label = "logo").animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "float",
    )
    Image(
        painter = painterResource(R.drawable.logo_was2up),
        contentDescription = stringResource(R.string.app_logo_description),
        contentScale = ContentScale.FillWidth,
        modifier = modifier
            .widthIn(max = LogoMaxWidth)
            .fillMaxWidth()
            .graphicsLayer {
                translationY = 4.dp.toPx() * float
                rotationZ = float
            },
    )
}

/** 문 앞에서 기다리는 친구들. */
@Composable
private fun DoorFriends(night: Boolean) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.padding(bottom = Dimens.SpacingSm),
    ) {
        BobbingFriend(Friend.FROG, size = 88.dp, delay = 0.33f, night = night)
        BobbingFriend(Friend.CAT, size = 118.dp, delay = 0f, night = night)
        BobbingFriend(Friend.SQUIRREL, size = 92.dp, delay = 0.66f, night = night)
    }
}

@Composable
private fun LoginPanel(state: LoginUiState, onLoginClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = Dimens.SpacingSm,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.navigationBarsPadding().padding(Dimens.ScreenPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.SpacingMd),
        ) {
            Text(
                text = stringResource(R.string.login_tagline),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            state.errorRes?.let {
                Text(
                    text = stringResource(it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                )
            }
            KakaoLoginButton(onClick = onLoginClick, isLoading = state.isLoading)
        }
    }
}

@Preview
@Composable
private fun LoginContentPreview() {
    Was2upTheme {
        LoginContent(state = LoginUiState(errorRes = R.string.common_error_network), onLoginClick = {})
    }
}
