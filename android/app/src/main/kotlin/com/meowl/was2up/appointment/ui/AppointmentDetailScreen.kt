package com.meowl.was2up.appointment.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.AppointmentDetail
import com.meowl.was2up.appointment.domain.AppointmentPhase
import com.meowl.was2up.appointment.domain.Participant
import com.meowl.was2up.appointment.domain.canRequestRecommendation
import com.meowl.was2up.common.ui.ConfirmDialog
import com.meowl.was2up.common.ui.OnForestNote
import com.meowl.was2up.common.ui.OnReturnEffect
import com.meowl.was2up.common.ui.StateContent
import com.meowl.was2up.common.ui.StickerCard
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.common.ui.Was2upTopBar
import com.meowl.was2up.common.ui.forest.ForestScreen
import com.meowl.was2up.common.ui.forestOutlinedColors
import com.meowl.was2up.common.ui.rememberDateTimeText
import com.meowl.was2up.common.ui.theme.Dimens
import com.meowl.was2up.friend.Friend
import com.meowl.was2up.friend.FriendAvatar
import com.meowl.was2up.friend.LocalFriendSelection

/** 상세 화면에서 다른 화면으로 가는 동작. 모두 약속 ID를 받는다. */
data class AppointmentDetailActions(
    val onBack: () -> Unit,
    val onDepartureClick: (Long) -> Unit,
    val onRecommendationClick: (Long) -> Unit,
    val onInviteClick: (Long) -> Unit,
    val onEditClick: (Long) -> Unit,
    /** 약속을 지우거나 약속에서 나간 뒤 상세 화면을 닫는다. */
    val onClosed: () -> Unit,
)

@Composable
fun AppointmentDetailScreen(
    actions: AppointmentDetailActions,
    viewModel: AppointmentDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actionState by viewModel.actionState.collectAsStateWithLifecycle()
    OnReturnEffect(viewModel::refresh)
    LaunchedEffect(actionState.isClosed) {
        if (actionState.isClosed) actions.onClosed()
    }
    AppointmentDetailContent(
        state = state,
        actionState = actionState,
        onRetry = viewModel::load,
        onDelete = viewModel::delete,
        onLeave = viewModel::leave,
        actions = actions,
    )
}

@Composable
fun AppointmentDetailContent(
    state: UiState<AppointmentDetail>,
    actionState: DetailActionState,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
    onLeave: () -> Unit,
    actions: AppointmentDetailActions,
) {
    ForestScreen {
        DetailScaffold(state, actionState, onRetry, onDelete, onLeave, actions)
    }
}

@Composable
private fun DetailScaffold(
    state: UiState<AppointmentDetail>,
    actionState: DetailActionState,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
    onLeave: () -> Unit,
    actions: AppointmentDetailActions,
) {
    Scaffold(
        containerColor = Color.Transparent,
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
                StickerCard(Modifier.fillMaxWidth()) {
                    DetailHeader(detail)
                }
                StickerCard(Modifier.fillMaxWidth()) {
                    ParticipantSection(detail.participants)
                }
                DetailActions(detail, actions)
                when {
                    // 주선자는 나갈 수 없고(약속을 취소해야 한다), 지난·취소 약속만 지울 수 있다.
                    detail.isHost && detail.phase != AppointmentPhase.UPCOMING -> DangerActionSection(
                        actionState = actionState,
                        actionRes = R.string.appointment_delete_action,
                        confirmTitleRes = R.string.appointment_delete_confirm_title,
                        confirmBodyRes = R.string.appointment_delete_confirm_body,
                        onConfirm = onDelete,
                    )
                    !detail.isHost -> DangerActionSection(
                        actionState = actionState,
                        actionRes = R.string.appointment_leave_action,
                        confirmTitleRes = R.string.appointment_leave_confirm_title,
                        confirmBodyRes = R.string.appointment_leave_confirm_body,
                        onConfirm = onLeave,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailHeader(detail: AppointmentDetail) {
    Column(
        modifier = Modifier.padding(Dimens.SpacingMd),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm),
    ) {
        PhaseBadge(detail.phase)
        Text(text = detail.title, style = MaterialTheme.typography.headlineSmall)
        Text(
            text = rememberDateTimeText(detail.startsAt),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val confirmed = detail.confirmedStationName
        if (confirmed != null) {
            Text(
                text = stringResource(R.string.appointment_confirmed_station, confirmed),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.tertiary,
            )
        } else {
            detail.recommendations.firstOrNull()?.let {
                Text(
                    text = stringResource(R.string.appointment_top_station, it.stationName),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        detail.confirmedRestaurant?.let { place ->
            Text(
                text = stringResource(R.string.appointment_confirmed_restaurant, place.name),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.tertiary,
            )
            val sub = listOf(place.category.substringAfterLast(">").trim(), place.address.trim()).filter { it.isNotEmpty() }
            if (sub.isNotEmpty()) {
                Text(
                    text = sub.joinToString(stringResource(R.string.common_separator)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (detail.keywords.isNotEmpty()) KeywordRow(detail.keywords)
    }
}

@Composable
private fun ParticipantSection(participants: List<Participant>) {
    Column(Modifier.padding(vertical = Dimens.SpacingSm)) {
        Text(
            text = stringResource(R.string.appointment_participant_count, participants.size),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = Dimens.SpacingMd, vertical = Dimens.SpacingSm),
        )
        participants.forEachIndexed { index, participant ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = Dimens.SpacingMd))
            val selection = LocalFriendSelection.current
            ListItem(
                // 카드 바탕색이 그대로 보이게 한다.
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = {
                    val friend = if (participant.isMe) selection.friend else Friend.forUser(participant.userId)
                    FriendAvatar(friend, size = Dimens.AvatarSize)
                },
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

/** 출발지 이름 → 주소 순으로 보인다. 정하지 않은 사람은 서버가 채운 집 근처 위치로 보이고, 집도 없으면 미정으로 보인다. */
@Composable
private fun startText(participant: Participant): String {
    val start = participant.start ?: return stringResource(R.string.appointment_start_unset)
    if (start.fromHome) return stringResource(R.string.appointment_start_home)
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
                OnForestNote(
                    text = stringResource(R.string.appointment_needs_participants_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (isUpcoming) {
            // 내 출발지와 키워드는 글자가 길어서 한 줄 전체를 쓰고, 주선자용 버튼은 그 아래 나란히 둔다. 글자가 중간에서 꺾이지 않는다.
            OutlinedButton(
                onClick = { actions.onDepartureClick(id) },
                colors = forestOutlinedColors(),
                modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.MinTouchTarget),
            ) {
                Text(stringResource(R.string.departure_title), textAlign = TextAlign.Center)
            }
            if (detail.isHost) {
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
                    listOf(
                        R.string.invite_title to { actions.onInviteClick(id) },
                        R.string.appointment_edit_title to { actions.onEditClick(id) },
                    ).forEach { (labelRes, onClick) ->
                        OutlinedButton(
                            onClick = onClick,
                            colors = forestOutlinedColors(),
                            contentPadding = PaddingValues(Dimens.SpacingSm),
                            modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = Dimens.MinTouchTarget),
                        ) {
                            Text(stringResource(labelRes), textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

/**
 * 되돌릴 수 없는 동작 버튼: 주선자의 약속 삭제(FR-A-06), 참여자의 약속 나가기(FR-A-07).
 * 누르면 확인 대화상자를 먼저 띄운다.
 */
@Composable
private fun DangerActionSection(
    actionState: DetailActionState,
    @StringRes actionRes: Int,
    @StringRes confirmTitleRes: Int,
    @StringRes confirmBodyRes: Int,
    onConfirm: () -> Unit,
) {
    var showConfirm by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
        actionState.errorRes?.let {
            OnForestNote(
                text = stringResource(it),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
            )
        }
        OutlinedButton(
            onClick = { showConfirm = true },
            enabled = !actionState.isWorking,
            colors = forestOutlinedColors(MaterialTheme.colorScheme.error),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.MinTouchTarget),
        ) {
            Text(stringResource(actionRes))
        }
    }
    if (showConfirm) {
        ConfirmDialog(
            titleRes = confirmTitleRes,
            bodyRes = confirmBodyRes,
            confirmRes = actionRes,
            onConfirm = {
                showConfirm = false
                onConfirm()
            },
            onDismiss = { showConfirm = false },
        )
    }
}
