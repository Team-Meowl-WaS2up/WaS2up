package com.meowl.was2up.appointment.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.AppointmentDetail
import com.meowl.was2up.appointment.domain.AppointmentPhase
import com.meowl.was2up.appointment.domain.Participant
import com.meowl.was2up.appointment.domain.canRequestRecommendation
import com.meowl.was2up.common.ui.StateContent
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.common.ui.Was2upTopBar
import com.meowl.was2up.common.ui.rememberDateTimeText
import com.meowl.was2up.common.ui.theme.Dimens

/** 상세 화면에서 다른 화면으로 가는 동작. 모두 약속 ID를 받는다. */
data class AppointmentDetailActions(
    val onBack: () -> Unit,
    val onDepartureClick: (Long) -> Unit,
    val onRecommendationClick: (Long) -> Unit,
    val onInviteClick: (Long) -> Unit,
    val onEditClick: (Long) -> Unit,
)

@Composable
fun AppointmentDetailScreen(
    actions: AppointmentDetailActions,
    viewModel: AppointmentDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AppointmentDetailContent(state = state, onRetry = viewModel::load, actions = actions)
}

@Composable
fun AppointmentDetailContent(
    state: UiState<AppointmentDetail>,
    onRetry: () -> Unit,
    actions: AppointmentDetailActions,
) {
    Scaffold(
        topBar = {
            Was2upTopBar(title = stringResource(R.string.appointment_detail_title), onBack = actions.onBack)
        },
    ) { innerPadding ->
        StateContent(
            state = state,
            onRetry = onRetry,
            modifier = Modifier.padding(innerPadding),
        ) { detail ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpacingLg),
            ) {
                DetailHeader(detail)
                ParticipantSection(detail.participants)
                DetailActions(detail, actions)
            }
        }
    }
}

@Composable
private fun DetailHeader(detail: AppointmentDetail) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
        PhaseBadge(detail.phase)
        Text(text = detail.title, style = MaterialTheme.typography.headlineSmall)
        Text(
            text = rememberDateTimeText(detail.startsAt),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        detail.recommendations.firstOrNull()?.let {
            Text(
                text = stringResource(R.string.appointment_top_station, it.stationName),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        if (detail.keywords.isNotEmpty()) KeywordRow(detail.keywords)
    }
}

@Composable
private fun ParticipantSection(participants: List<Participant>) {
    Column {
        Text(
            text = stringResource(R.string.appointment_participant_count, participants.size),
            style = MaterialTheme.typography.titleMedium,
        )
        participants.forEachIndexed { index, participant ->
            if (index > 0) HorizontalDivider()
            ListItem(
                supportingContent = { Text(startText(participant)) },
                trailingContent = if (participant.isHost) {
                    { Text(stringResource(R.string.appointment_host_label)) }
                } else {
                    null
                },
            ) {
                Text(participant.nickname ?: stringResource(R.string.appointment_no_nickname))
            }
        }
    }
}

/** 출발지 이름 → 주소 순으로 보이고, 입력하지 않았으면 집에서 출발한다고 보인다. */
@Composable
private fun startText(participant: Participant): String {
    val start = participant.start ?: return stringResource(R.string.appointment_start_home)
    val place = start.label ?: start.address ?: return stringResource(R.string.appointment_start_set)
    return stringResource(R.string.appointment_start_place, place)
}

@Composable
private fun DetailActions(detail: AppointmentDetail, actions: AppointmentDetailActions) {
    val id = detail.id
    val isUpcoming = detail.phase == AppointmentPhase.UPCOMING
    val buttonModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = Dimens.MinTouchTarget)

    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
        if (detail.recommendations.isNotEmpty()) {
            Button(onClick = { actions.onRecommendationClick(id) }, modifier = buttonModifier) {
                Text(stringResource(R.string.appointment_action_view_recommendation))
            }
        } else if (isUpcoming) {
            Button(
                onClick = { actions.onRecommendationClick(id) },
                enabled = detail.canRequestRecommendation,
                modifier = buttonModifier,
            ) {
                Text(stringResource(R.string.appointment_action_recommend))
            }
            if (!detail.canRequestRecommendation) {
                Text(
                    text = stringResource(R.string.appointment_needs_participants_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (isUpcoming) {
            OutlinedButton(onClick = { actions.onDepartureClick(id) }, modifier = buttonModifier) {
                Text(stringResource(R.string.departure_title))
            }
            if (detail.isHost) {
                OutlinedButton(onClick = { actions.onInviteClick(id) }, modifier = buttonModifier) {
                    Text(stringResource(R.string.invite_title))
                }
                OutlinedButton(onClick = { actions.onEditClick(id) }, modifier = buttonModifier) {
                    Text(stringResource(R.string.appointment_edit_title))
                }
            }
        }
    }
}
