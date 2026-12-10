package com.meowl.was2up.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.AppointmentSummary
import com.meowl.was2up.common.ui.OnReturnEffect
import com.meowl.was2up.common.ui.StickerCard
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.common.ui.Was2upTopBar
import com.meowl.was2up.common.ui.theme.Dimens
import kotlinx.coroutines.delay
import java.time.Instant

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

/** 1초마다 갱신되는 현재 시각. 카운트다운을 초 단위로 보이려고 쓴다. */
@Composable
private fun rememberNow(): Instant {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = Instant.now()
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
    Scaffold(
        topBar = {
            Was2upTopBar(
                title = stringResource(R.string.app_name),
                actions = {
                    IconButton(onClick = onSettingsClick) {
                        Icon(painterResource(R.drawable.ic_settings), contentDescription = stringResource(R.string.settings_title))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpacingMd),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            WaddlingMascot(description = stringResource(R.string.main_mascot_description))
            val name = state.nickname
            Text(
                text = if (name.isNullOrBlank()) stringResource(R.string.main_greeting_no_name) else stringResource(R.string.main_greeting, name),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.main_question),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            UpcomingSection(state.upcoming, onRetry, onAppointmentClick)
            Button(
                onClick = onCreateClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary,
                ),
                modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.MinTouchTarget),
            ) { Text(stringResource(R.string.main_create)) }
            OutlinedButton(
                onClick = onSeeAllClick,
                modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.MinTouchTarget),
            ) { Text(stringResource(R.string.main_see_all)) }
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
    val countdown = countdownOf(appointment.startsAt, now)
    StickerCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            Modifier.fillMaxWidth().padding(Dimens.SpacingMd),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                appointment.title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f).padding(end = Dimens.SpacingSm),
            )
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = when {
                        countdown.started -> stringResource(R.string.main_countdown_started)
                        countdown.days == 0L -> stringResource(R.string.main_countdown_dday)
                        else -> stringResource(R.string.main_countdown_days, countdown.days)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.tertiary,
                )
                if (!countdown.started) {
                    Text(
                        stringResource(R.string.main_countdown_time, countdown.hours, countdown.minutes, countdown.seconds),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}
