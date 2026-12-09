package com.meowl.was2up.auth.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.meowl.was2up.common.ui.Was2upTopBar
import com.meowl.was2up.common.ui.theme.Dimens
import com.meowl.was2up.place.AddressSearchSheet
import com.meowl.was2up.place.displayAddress
import com.meowl.was2up.common.ui.theme.Was2upTheme

@Composable
fun ProfileSetupScreen(
    onSaved: () -> Unit,
    viewModel: ProfileSetupViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isSaved) {
        if (state.isSaved) onSaved()
    }
    ProfileSetupContent(
        state = state,
        onNicknameChange = viewModel::onNicknameChange,
        onHomeAddressSelected = viewModel::onHomeAddressSelected,
        onSave = viewModel::save,
    )
}

/** SCR-01 프로필 입력. 처음 로그인한 사용자가 닉네임과 집 주소를 넣는다. */
@Composable
fun ProfileSetupContent(
    state: ProfileSetupUiState,
    onNicknameChange: (String) -> Unit,
    onHomeAddressSelected: (HomeAddress) -> Unit,
    onSave: () -> Unit,
) {
    var showAddressSheet by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = { Was2upTopBar(title = stringResource(R.string.profile_title)) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpacingLg),
        ) {
            Text(
                text = stringResource(R.string.profile_intro),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            NicknameField(state, onNicknameChange)
            HomeAddressField(state.homeAddress, onSearchClick = { showAddressSheet = true })
            state.errorRes?.let {
                Text(
                    text = stringResource(it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                )
            }
            Button(
                onClick = onSave,
                enabled = state.canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Dimens.MinTouchTarget),
            ) {
                Text(stringResource(if (state.isSaving) R.string.profile_saving else R.string.profile_save))
            }
        }
    }

    if (showAddressSheet) {
        AddressSearchSheet(
            onSelect = {
                onHomeAddressSelected(HomeAddress(address = it.displayAddress(), lat = it.location.lat, lng = it.location.lng))
                showAddressSheet = false
            },
            onDismiss = { showAddressSheet = false },
        )
    }
}

@Composable
private fun NicknameField(state: ProfileSetupUiState, onNicknameChange: (String) -> Unit) {
    val errorRes = state.nicknameErrorRes
    OutlinedTextField(
        value = state.nickname,
        onValueChange = onNicknameChange,
        label = { Text(stringResource(R.string.profile_nickname_label)) },
        singleLine = true,
        isError = errorRes != null,
        supportingText = {
            Text(
                if (errorRes != null) {
                    stringResource(errorRes)
                } else {
                    stringResource(R.string.profile_nickname_help, state.nickname.length, NICKNAME_MAX_LENGTH)
                },
            )
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun HomeAddressField(address: HomeAddress?, onSearchClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
        Text(text = stringResource(R.string.profile_home_label), style = MaterialTheme.typography.titleSmall)
        Text(
            text = address?.address ?: stringResource(R.string.profile_home_empty),
            style = MaterialTheme.typography.bodyLarge,
            color = if (address == null) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
        Text(
            text = stringResource(R.string.profile_home_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = onSearchClick,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.MinTouchTarget),
        ) {
            Text(stringResource(if (address == null) R.string.profile_home_search else R.string.profile_home_change))
        }
    }
}

@Preview
@Composable
private fun ProfileSetupContentPreview() {
    Was2upTheme {
        ProfileSetupContent(
            state = ProfileSetupUiState(nickname = "예슬", nicknameErrorRes = R.string.profile_nickname_taken),
            onNicknameChange = {},
            onHomeAddressSelected = {},
            onSave = {},
        )
    }
}
