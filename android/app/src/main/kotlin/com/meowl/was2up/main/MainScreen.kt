package com.meowl.was2up.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.AppointmentSummary
import com.meowl.was2up.common.ui.DisplayZone
import com.meowl.was2up.common.ui.OnReturnEffect
import com.meowl.was2up.common.ui.StickerCard
import com.meowl.was2up.common.ui.TopBarIconButton
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.common.ui.forest.LocalForestSky
import com.meowl.was2up.common.ui.forest.SkyTime
import com.meowl.was2up.common.ui.forest.StatusBarIcons
import com.meowl.was2up.common.ui.forest.rememberSkyTime
import com.meowl.was2up.common.ui.forest.titleColor
import com.meowl.was2up.common.ui.rememberTimeText
import com.meowl.was2up.common.ui.theme.Dimens
import com.meowl.was2up.common.ui.theme.HomeSkyTopDay
import com.meowl.was2up.common.ui.theme.HomeSkyTopNight
import com.meowl.was2up.common.ui.theme.HomeSkyTopSunset
import com.meowl.was2up.friend.FriendAvatar
import com.meowl.was2up.friend.FriendPickerDialog
import com.meowl.was2up.friend.LocalFriendSelection
import kotlinx.coroutines.delay
import java.time.Instant

/** 아래 패널의 둥근 모서리 뒤로 장면이 비치도록 겹치는 높이. */
private val PanelOverlap = 36.dp

@Composable
fun MainScreen(
    onAppointmentClick: (Long) -> Unit,
    onCreateClick: () -> Unit,
    onSeeAllClick: () -> Unit,
    onSettingsClick: () -> Unit,
    viewModel: MainViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    OnReturnEffect(viewModel::refresh)
    MainContent(state, viewModel::load, onAppointmentClick, onCreateClick, onSeeAllClick, onSettingsClick)
}

/** 1초마다 갱신되는 현재 시각. 남은 시간을 초까지 보여 주고, 약속 시각이 지나면 "시작했어요"로 바뀐다. */
@Composable
private fun rememberNow(): Instant {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Instant.now()
            // 다음 초가 시작될 때까지 기다린다.
            delay(1_000L - now.toEpochMilli() % 1_000L)
        }
    }
    return now
}

@Composable
fun MainContent(
    state: MainUiState,
    onRetry: () -> Unit,
    onAppointmentClick: (Long) -> Unit,
    onCreateClick: () -> Unit,
    onSeeAllClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    val sky = rememberSkyTime()
    val selection = LocalFriendSelection.current
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var panelHeight by remember { mutableIntStateOf(0) }
    var areaSize by remember { mutableStateOf(IntSize.Zero) }
    StatusBarIcons(dark = sky != SkyTime.NIGHT)

    val skyTop = when (sky) {
        SkyTime.DAY -> HomeSkyTopDay
        SkyTime.SUNSET -> HomeSkyTopSunset
        SkyTime.NIGHT -> HomeSkyTopNight
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(skyTop).clipToBounds().onSizeChanged { areaSize = it },
    ) {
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
        }

        // 글자를 크게 키워도 버튼까지 닿을 수 있게 전체를 스크롤한다.
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(min = screenHeight),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.statusBarsPadding().padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpacingSm),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm),
                ) {
                    CompositionLocalProvider(LocalForestSky provides sky) {
                        Header(sky, onFriendClick = { showPicker = true }, onSettingsClick = onSettingsClick)
                    }
                    Greeting(state.nickname)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val friendName = stringResource(selection.friend.nameRes)
                    WaddlingMascot(
                        friend = selection.friend,
                        description = stringResource(R.string.main_mascot_description, friendName),
                        night = sky == SkyTime.NIGHT,
                        onClick = { selection.onSelect(selection.friend.next()) },
                        area = { areaSize },
                        modifier = Modifier.padding(bottom = Dimens.SpacingXs),
                    )
                    Surface(
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = Dimens.SpacingSm,
                        modifier = Modifier.fillMaxWidth().onSizeChanged { panelHeight = it.height },
                    ) {
                        Column(
                            modifier = Modifier.navigationBarsPadding().padding(Dimens.ScreenPadding),
                            verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm),
                        ) {
                            UpcomingSection(state.upcoming, onRetry, onAppointmentClick)
                            PanelButtons(onSeeAllClick, onCreateClick)
                        }
                    }
                }
            }
        }
    }

    if (showPicker) {
        FriendPickerDialog(selection.friend, onSelect = selection.onSelect, onDismiss = { showPicker = false })
    }
}

@Composable
private fun Header(sky: SkyTime, onFriendClick: () -> Unit, onSettingsClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            color = sky.titleColor(),
            modifier = Modifier.weight(1f),
        )
        val pickerDescription = stringResource(R.string.friend_picker_open)
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shadowElevation = Dimens.SpacingXs,
            modifier = Modifier.padding(horizontal = Dimens.SpacingXs),
        ) {
            IconButton(onClick = onFriendClick, modifier = Modifier.semantics { contentDescription = pickerDescription }) {
                FriendAvatar(LocalFriendSelection.current.friend, size = Dimens.AvatarSize)
            }
        }
        TopBarIconButton(onSettingsClick, R.drawable.ic_settings, stringResource(R.string.settings_title))
    }
}

@Composable
private fun Greeting(nickname: String?) {
    StickerCard(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Dimens.SpacingMd),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = if (nickname.isNullOrBlank()) {
                    stringResource(R.string.main_greeting_no_name)
                } else {
                    stringResource(R.string.main_greeting, nickname)
                },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.main_question),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PanelButtons(onSeeAllClick: () -> Unit, onCreateClick: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
        val modifier = Modifier.weight(1f).heightIn(min = Dimens.KakaoButtonHeight)
        val padding = PaddingValues(horizontal = Dimens.SpacingSm, vertical = Dimens.SpacingSm)
        Button(onClick = onSeeAllClick, modifier = modifier, contentPadding = padding) {
            Text(stringResource(R.string.main_see_all), textAlign = TextAlign.Center)
        }
        Button(
            onClick = onCreateClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary,
            ),
            modifier = modifier,
            contentPadding = padding,
        ) {
            Text(stringResource(R.string.main_create), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun UpcomingSection(
    upcoming: UiState<List<AppointmentSummary>>,
    onRetry: () -> Unit,
    onAppointmentClick: (Long) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
        Text(stringResource(R.string.main_upcoming_title), style = MaterialTheme.typography.titleMedium)
        when (upcoming) {
            UiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            UiState.Empty -> Text(
                stringResource(R.string.main_upcoming_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is UiState.Error -> Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
                Text(stringResource(upcoming.messageRes), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.common_retry)) }
            }
            is UiState.Success -> {
                val now = rememberNow()
                upcoming.data.forEach { appointment ->
                    CountdownCard(appointment, now) { onAppointmentClick(appointment.id) }
                }
            }
        }
    }
}

@Composable
private fun CountdownCard(appointment: AppointmentSummary, now: Instant, onClick: () -> Unit) {
    val days = daysUntil(appointment.startsAt, now, DisplayZone)
    val started = hasStarted(appointment.startsAt, now)
    val timeText = rememberTimeText(appointment.startsAt)
    StickerCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Column(
            modifier = Modifier.padding(horizontal = Dimens.SpacingMd, vertical = Dimens.SpacingSm),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpacingXs),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    appointment.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = Dimens.SpacingSm),
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                ) {
                    Text(
                        text = when {
                            started -> stringResource(R.string.main_countdown_started)
                            days <= 0L -> stringResource(R.string.main_countdown_dday)
                            else -> stringResource(R.string.main_countdown_days, days)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = Dimens.SpacingSm, vertical = Dimens.SpacingXs),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    timeText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (!started) {
                    val left = remainingUntil(appointment.startsAt, now)
                    Text(
                        text = stringResource(R.string.main_countdown_remaining, left.days, left.hours, left.minutes, left.seconds),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
