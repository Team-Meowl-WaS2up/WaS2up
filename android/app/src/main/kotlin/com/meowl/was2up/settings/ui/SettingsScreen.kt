package com.meowl.was2up.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowl.was2up.R
import com.meowl.was2up.auth.domain.HomeAddress
import com.meowl.was2up.auth.domain.NICKNAME_MAX_LENGTH
import com.meowl.was2up.common.platform.AppLanguage
import com.meowl.was2up.common.ui.ConfirmDialog
import com.meowl.was2up.common.ui.StateContent
import com.meowl.was2up.common.ui.StickerCard
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.common.ui.Was2upTopBar
import com.meowl.was2up.common.ui.anyLanguageKeyboard
import com.meowl.was2up.common.ui.theme.Dimens
import com.meowl.was2up.common.ui.theme.Was2upTheme
import com.meowl.was2up.place.AddressSearchSheet
import com.meowl.was2up.place.displayAddress

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsContent(
        state = state,
        actions = SettingsActions(
            onBack = onBack,
            onRetry = viewModel::load,
            onNicknameChange = viewModel::onNicknameChange,
            onHomeSelected = viewModel::onHomeSelected,
            onSaveProfile = viewModel::saveProfile,
            onLogout = viewModel::logout,
            onWithdraw = viewModel::withdraw,
        ),
    )
}

data class SettingsActions(
    val onBack: () -> Unit,
    val onRetry: () -> Unit,
    val onNicknameChange: (String) -> Unit,
    val onHomeSelected: (HomeAddress) -> Unit,
    val onSaveProfile: () -> Unit,
    val onLogout: () -> Unit,
    val onWithdraw: () -> Unit,
)

/** SCR-08 설정. 위는 프로필, 아래는 계정(로그아웃·탈퇴). */
@Composable
fun SettingsContent(state: SettingsUiState, actions: SettingsActions) {
    Scaffold(
        topBar = { Was2upTopBar(title = stringResource(R.string.settings_title), onBack = actions.onBack) },
    ) { innerPadding ->
        StateContent(
            state = state.profile,
            onRetry = actions.onRetry,
            modifier = Modifier.padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpacingLg),
            ) {
                ProfileCard(state, actions)
                LanguageCard()
                state.errorRes?.let {
                    Text(
                        text = stringResource(it),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                    )
                }
                AccountCard(state.isLeaving, actions)
            }
        }
    }
}

@Composable
private fun ProfileCard(state: SettingsUiState, actions: SettingsActions) {
    var showAddressSheet by rememberSaveable { mutableStateOf(false) }
    val buttonModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = Dimens.MinTouchTarget)

    StickerCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Dimens.SpacingMd), verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
            Text(stringResource(R.string.settings_profile_title), style = MaterialTheme.typography.titleMedium)
            val nicknameError = state.nicknameErrorRes
            OutlinedTextField(
                value = state.nickname,
                onValueChange = actions.onNicknameChange,
                label = { Text(stringResource(R.string.profile_nickname_label)) },
                singleLine = true,
                isError = nicknameError != null,
                supportingText = {
                    Text(
                        if (nicknameError != null) {
                            stringResource(nicknameError)
                        } else {
                            stringResource(R.string.profile_nickname_help, state.nickname.length, NICKNAME_MAX_LENGTH)
                        },
                    )
                },
                keyboardOptions = anyLanguageKeyboard(ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )
            Text(stringResource(R.string.profile_home_label), style = MaterialTheme.typography.titleSmall)
            Text(
                text = state.home?.address ?: stringResource(R.string.profile_home_empty),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = stringResource(R.string.settings_home_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = { showAddressSheet = true }, modifier = buttonModifier) {
                Text(stringResource(R.string.profile_home_change))
            }
            if (state.justSaved) {
                Text(
                    text = stringResource(R.string.settings_profile_saved),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Button(onClick = actions.onSaveProfile, enabled = state.canSave, modifier = buttonModifier) {
                Text(stringResource(if (state.isSaving) R.string.appointment_saving else R.string.settings_profile_save))
            }
        }
    }

    if (showAddressSheet) {
        AddressSearchSheet(
            onSelect = {
                actions.onHomeSelected(HomeAddress(address = it.displayAddress(), lat = it.location.lat, lng = it.location.lng))
                showAddressSheet = false
            },
            onDismiss = { showAddressSheet = false },
        )
    }
}

/** 화면 언어(한국어·English)를 고른다. 고르면 바로 바뀐다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguageCard() {
    var selected by remember { mutableStateOf(AppLanguage.current()) }
    StickerCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Dimens.SpacingMd), verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
            Text(stringResource(R.string.settings_language_title), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
                listOf(
                    AppLanguage.SYSTEM to R.string.settings_language_system,
                    AppLanguage.KOREAN to R.string.settings_language_ko,
                    AppLanguage.ENGLISH to R.string.settings_language_en,
                ).forEach { (language, label) ->
                    FilterChip(
                        selected = selected == language,
                        onClick = {
                            selected = language
                            AppLanguage.apply(language)
                        },
                        label = { Text(stringResource(label)) },
                        modifier = Modifier.heightIn(min = Dimens.MinTouchTarget),
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountCard(isLeaving: Boolean, actions: SettingsActions) {
    var showWithdrawConfirm by rememberSaveable { mutableStateOf(false) }
    val buttonModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = Dimens.MinTouchTarget)

    StickerCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Dimens.SpacingMd), verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
            Text(stringResource(R.string.settings_account_title), style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = actions.onLogout, enabled = !isLeaving, modifier = buttonModifier) {
                Text(stringResource(R.string.settings_logout))
            }
            TextButton(
                onClick = { showWithdrawConfirm = true },
                enabled = !isLeaving,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = buttonModifier,
            ) {
                Text(stringResource(R.string.settings_withdraw))
            }
        }
    }

    if (showWithdrawConfirm) {
        ConfirmDialog(
            titleRes = R.string.settings_withdraw_confirm_title,
            bodyRes = R.string.settings_withdraw_confirm_body,
            confirmRes = R.string.settings_withdraw,
            onConfirm = {
                showWithdrawConfirm = false
                actions.onWithdraw()
            },
            onDismiss = { showWithdrawConfirm = false },
        )
    }
}

@Preview
@Composable
private fun SettingsContentPreview() {
    val home = HomeAddress("서울 동작구 흑석로 84", 37.5048, 126.957)
    Was2upTheme {
        SettingsContent(
            state = SettingsUiState(
                profile = UiState.Success(Unit),
                nickname = "예슬",
                savedNickname = "예슬",
                home = home,
                savedHome = home,
            ),
            actions = SettingsActions({}, {}, {}, {}, {}, {}, {}),
        )
    }
}
