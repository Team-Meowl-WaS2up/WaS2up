package com.meowl.was2up.appointment.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.AppointmentDetail
import com.meowl.was2up.appointment.domain.AppointmentPhase
import com.meowl.was2up.appointment.domain.Participant
import com.meowl.was2up.appointment.domain.UserSummary
import com.meowl.was2up.common.ui.ConfirmDialog
import com.meowl.was2up.common.ui.StateContent
import com.meowl.was2up.common.ui.StickerCard
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.common.ui.Was2upTopBar
import com.meowl.was2up.common.ui.anyLanguageKeyboard
import com.meowl.was2up.common.ui.theme.Dimens
import com.meowl.was2up.common.ui.theme.Was2upTheme
import java.time.Instant

@Composable
fun InviteScreen(
    onBack: () -> Unit,
    viewModel: InviteViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    InviteContent(
        state = state,
        actions = InviteActions(
            onBack = onBack,
            onRetry = viewModel::load,
            onQueryChange = viewModel::onQueryChange,
            onRetrySearch = viewModel::retrySearch,
            onInvite = viewModel::invite,
            onRemove = viewModel::remove,
        ),
    )
}

data class InviteActions(
    val onBack: () -> Unit,
    val onRetry: () -> Unit,
    val onQueryChange: (String) -> Unit,
    val onRetrySearch: () -> Unit,
    val onInvite: (UserSummary) -> Unit,
    val onRemove: (Long) -> Unit,
)

/** SCR-05 친구 초대. 위에서 닉네임으로 찾아 초대하고, 아래에서 지금 참여자를 보고 내보낸다. */
@Composable
fun InviteContent(state: InviteUiState, actions: InviteActions) {
    Scaffold(
        topBar = { Was2upTopBar(title = stringResource(R.string.invite_title), onBack = actions.onBack) },
    ) { innerPadding ->
        StateContent(
            state = state.appointment,
            onRetry = actions.onRetry,
            modifier = Modifier.padding(innerPadding),
        ) { detail ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpacingLg),
            ) {
                ShareLinkButton(title = detail.title, inviteCode = detail.inviteCode)
                SearchSection(state, actions)
                state.errorRes?.let {
                    Text(
                        text = stringResource(it),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                    )
                }
                ParticipantCard(detail.participants, state.busyUserIds, actions.onRemove)
            }
        }
    }
}

@Composable
private fun SearchSection(state: InviteUiState, actions: InviteActions) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
        OutlinedTextField(
            value = state.query,
            onValueChange = actions.onQueryChange,
            label = { Text(stringResource(R.string.invite_search_label)) },
            placeholder = { Text(stringResource(R.string.invite_search_placeholder)) },
            singleLine = true,
            keyboardOptions = anyLanguageKeyboard(ImeAction.Search),
            modifier = Modifier.fillMaxWidth(),
        )
        when (val results = state.results) {
            null -> HintText(stringResource(R.string.invite_search_hint))
            UiState.Loading -> Box(Modifier.fillMaxWidth().padding(Dimens.SpacingMd), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            UiState.Empty -> HintText(stringResource(R.string.invite_search_empty))
            is UiState.Error -> Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
                HintText(stringResource(results.messageRes))
                OutlinedButton(onClick = actions.onRetrySearch, modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)) {
                    Text(stringResource(R.string.common_retry))
                }
            }
            is UiState.Success -> StickerCard(Modifier.fillMaxWidth()) {
                results.data.forEachIndexed { index, user ->
                    if (index > 0) HorizontalDivider(Modifier.padding(horizontal = Dimens.SpacingMd))
                    SearchResultRow(
                        user = user,
                        isParticipant = user.id in state.participantIds,
                        isBusy = user.id in state.busyUserIds,
                        onInvite = { actions.onInvite(user) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(user: UserSummary, isParticipant: Boolean, isBusy: Boolean, onInvite: () -> Unit) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = { InitialAvatar(user.nickname) },
        trailingContent = {
            if (isParticipant) {
                Text(
                    text = stringResource(R.string.invite_joined),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Button(onClick = onInvite, enabled = !isBusy, modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)) {
                    Text(stringResource(R.string.invite_action))
                }
            }
        },
        headlineContent = { Text(user.nickname, style = MaterialTheme.typography.bodyLarge) },
    )
}

@Composable
private fun ParticipantCard(participants: List<Participant>, busyUserIds: Set<Long>, onRemove: (Long) -> Unit) {
    var removing by rememberSaveable { mutableStateOf<Long?>(null) }
    StickerCard(Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.appointment_participant_count, participants.size),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = Dimens.SpacingMd, end = Dimens.SpacingMd, top = Dimens.SpacingMd),
        )
        participants.forEachIndexed { index, participant ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = Dimens.SpacingMd))
            val name = participant.nickname ?: stringResource(R.string.appointment_no_nickname)
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { InitialAvatar(name) },
                headlineContent = { Text(name, style = MaterialTheme.typography.bodyLarge) },
                trailingContent = {
                    if (participant.isHost) {
                        Text(stringResource(R.string.appointment_host_label), style = MaterialTheme.typography.labelMedium)
                    } else {
                        TextButton(
                            onClick = { removing = participant.userId },
                            enabled = participant.userId !in busyUserIds,
                            modifier = Modifier.heightIn(min = Dimens.MinTouchTarget),
                        ) {
                            Text(stringResource(R.string.invite_remove_action), color = MaterialTheme.colorScheme.error)
                        }
                    }
                },
            )
        }
    }
    removing?.let { userId ->
        ConfirmDialog(
            titleRes = R.string.invite_remove_confirm_title,
            bodyRes = R.string.invite_remove_confirm_body,
            confirmRes = R.string.invite_remove_action,
            onConfirm = {
                removing = null
                onRemove(userId)
            },
            onDismiss = { removing = null },
        )
    }
}

/** 닉네임 첫 글자를 담은 동그라미. 사진 대신 쓴다. */
@Composable
private fun InitialAvatar(name: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.size(Dimens.AvatarSize),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text = name.take(1), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun HintText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = Dimens.SpacingSm),
    )
}

@Preview
@Composable
private fun InviteContentPreview() {
    val detail = AppointmentDetail(
        id = 1,
        title = "기말 끝나고 저녁",
        startsAt = Instant.parse("2026-12-14T10:00:00Z"),
        phase = AppointmentPhase.UPCOMING,
        isHost = true,
        keywords = emptyList(),
        participants = listOf(
            Participant(1, "예슬", isHost = true, start = null, keywords = emptyList()),
            Participant(2, "은송", isHost = false, start = null, keywords = emptyList()),
        ),
        recommendations = emptyList(),
    )
    Was2upTheme {
        InviteContent(
            state = InviteUiState(
                appointment = UiState.Success(detail),
                query = "송",
                results = UiState.Success(listOf(UserSummary(2, "은송"), UserSummary(3, "송이"))),
            ),
            actions = InviteActions({}, {}, {}, {}, {}, {}),
        )
    }
}

/** 초대 링크를 공유 창으로 보낸다. 링크는 배포 후에 눌러서 열 수 있게 되므로 안내 문구도 함께 보여 준다. */
@Composable
private fun ShareLinkButton(title: String, inviteCode: String) {
    if (inviteCode.isBlank()) return
    var notice by rememberSaveable { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val message = stringResource(R.string.invite_share_message, title, "was2up://join?code=$inviteCode")
    val chooserTitle = stringResource(R.string.invite_share_chooser)
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
        Button(
            onClick = {
                notice = true
                val send = android.content.Intent(android.content.Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(android.content.Intent.EXTRA_TEXT, message)
                context.startActivity(android.content.Intent.createChooser(send, chooserTitle))
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.MinTouchTarget),
        ) { Text(stringResource(R.string.invite_share_action)) }
        if (notice) {
            Text(
                text = stringResource(R.string.invite_share_coming_soon),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}
