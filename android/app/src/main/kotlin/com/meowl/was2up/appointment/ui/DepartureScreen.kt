package com.meowl.was2up.appointment.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.MY_KEYWORDS_MAX
import com.meowl.was2up.appointment.domain.StartPoint
import com.meowl.was2up.common.ui.StateContent
import com.meowl.was2up.common.ui.StickerCard
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.common.ui.Was2upTopBar
import com.meowl.was2up.common.ui.anyLanguageKeyboard
import com.meowl.was2up.common.ui.theme.Dimens
import com.meowl.was2up.common.ui.theme.Was2upTheme
import com.meowl.was2up.place.AddressSearchSheet

@Composable
fun DepartureScreen(
    onBack: () -> Unit,
    viewModel: DepartureViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isSaved) {
        if (state.isSaved) onBack()
    }
    DepartureContent(
        state = state,
        actions = DepartureActions(
            onBack = onBack,
            onRetry = viewModel::load,
            onStartSelected = viewModel::onStartSelected,
            onUseHome = viewModel::useHome,
            onClearStart = viewModel::clearStart,
            onKeywordInputChange = viewModel::onKeywordInputChange,
            onAddKeyword = viewModel::addKeyword,
            onAddSuggestion = viewModel::addSuggestion,
            onRemoveKeyword = viewModel::removeKeyword,
            onSave = viewModel::save,
        ),
    )
}

data class DepartureActions(
    val onBack: () -> Unit,
    val onRetry: () -> Unit,
    val onStartSelected: (StartPoint) -> Unit,
    val onUseHome: () -> Unit,
    val onClearStart: () -> Unit,
    val onKeywordInputChange: (String) -> Unit,
    val onAddKeyword: () -> Unit,
    val onAddSuggestion: (String) -> Unit,
    val onRemoveKeyword: (String) -> Unit,
    val onSave: () -> Unit,
)

/** SCR-06 내 출발지와 음식 키워드. */
@Composable
fun DepartureContent(state: DepartureUiState, actions: DepartureActions) {
    Scaffold(
        topBar = { Was2upTopBar(title = stringResource(R.string.departure_title), onBack = actions.onBack) },
    ) { innerPadding ->
        StateContent(
            state = state.form,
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
                StartCard(state, actions)
                KeywordCard(state, actions)
                state.errorRes?.let {
                    Text(
                        text = stringResource(it),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                    )
                }
                Button(
                    onClick = actions.onSave,
                    enabled = !state.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.MinTouchTarget),
                ) {
                    Text(stringResource(if (state.isSaving) R.string.appointment_saving else R.string.departure_save))
                }
            }
        }
    }
}

@Composable
private fun StartCard(state: DepartureUiState, actions: DepartureActions) {
    var showSearch by rememberSaveable { mutableStateOf(false) }
    val buttonModifier = Modifier.heightIn(min = Dimens.MinTouchTarget)

    StickerCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Dimens.SpacingMd), verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
            Text(stringResource(R.string.departure_start_label), style = MaterialTheme.typography.titleMedium)
            Text(
                text = startText(state),
                style = MaterialTheme.typography.bodyLarge,
                color = if (state.start == null && !state.isStartHome) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.departure_start_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSm),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm),
            ) {
                if (state.home != null && state.start != null) {
                    FilledTonalButton(onClick = actions.onUseHome, modifier = buttonModifier) {
                        Text(stringResource(R.string.departure_use_home))
                    }
                }
                OutlinedButton(onClick = { showSearch = true }, modifier = buttonModifier) {
                    Text(stringResource(R.string.departure_search_place))
                }
                if (state.start != null) {
                    TextButton(onClick = actions.onClearStart, modifier = buttonModifier) {
                        Text(stringResource(R.string.departure_clear_start))
                    }
                }
            }
        }
    }

    if (showSearch) {
        AddressSearchSheet(
            onSelect = {
                actions.onStartSelected(
                    StartPoint(label = it.name, address = it.address.ifBlank { null }, lat = it.location.lat, lng = it.location.lng),
                )
                showSearch = false
            },
            onDismiss = { showSearch = false },
        )
    }
}

/** 집이면 "집", 장소면 이름(주소), 정하지 않았으면 안내 문구. 집 주소 자체는 보이지 않는다. */
@Composable
private fun startText(state: DepartureUiState): String {
    if (state.isStartHome) return stringResource(R.string.departure_start_home)
    val start = state.start ?: return stringResource(R.string.departure_start_empty)
    val label = start.label
    val address = start.address
    return when {
        label != null && address != null && label != address -> stringResource(R.string.departure_start_place_address, label, address)
        else -> label ?: address ?: stringResource(R.string.appointment_start_set)
    }
}

@Composable
private fun KeywordCard(state: DepartureUiState, actions: DepartureActions) {
    StickerCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Dimens.SpacingMd), verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
            Text(
                text = stringResource(R.string.departure_keyword_label, state.keywords.size, MY_KEYWORDS_MAX),
                style = MaterialTheme.typography.titleMedium,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
                OutlinedTextField(
                    value = state.keywordInput,
                    onValueChange = actions.onKeywordInputChange,
                    placeholder = { Text(stringResource(R.string.departure_keyword_placeholder)) },
                    singleLine = true,
                    enabled = state.keywords.size < MY_KEYWORDS_MAX,
                    keyboardOptions = anyLanguageKeyboard(ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { actions.onAddKeyword() }),
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = actions.onAddKeyword,
                    enabled = state.canAddKeyword,
                    modifier = Modifier.heightIn(min = Dimens.MinTouchTarget),
                ) {
                    Text(stringResource(R.string.departure_keyword_add))
                }
            }
            if (state.keywords.isEmpty()) {
                Text(
                    text = stringResource(R.string.departure_keyword_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
                    state.keywords.forEach { keyword -> MyKeywordChip(keyword, onRemove = { actions.onRemoveKeyword(keyword) }) }
                }
            }
            if (state.suggestions.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.departure_keyword_suggestions),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
                    state.suggestions.forEach { keyword ->
                        SuggestionChip(onClick = { actions.onAddSuggestion(keyword) }, label = { Text(keyword) })
                    }
                }
            }
        }
    }
}

@Composable
private fun MyKeywordChip(keyword: String, onRemove: () -> Unit) {
    val description = stringResource(R.string.departure_keyword_remove, keyword)
    InputChip(
        selected = true,
        onClick = onRemove,
        label = { Text(keyword) },
        trailingIcon = {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = null,
                modifier = Modifier.padding(start = Dimens.SpacingXs),
            )
        },
        colors = InputChipDefaults.inputChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
            selectedTrailingIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        modifier = Modifier.semantics { contentDescription = description },
    )
}

@Preview
@Composable
private fun DepartureContentPreview() {
    val home = StartPoint(label = null, address = "서울 동작구", lat = 37.5, lng = 126.95)
    Was2upTheme {
        DepartureContent(
            state = DepartureUiState(
                form = UiState.Success(Unit),
                start = StartPoint(label = "중앙대학교", address = "서울 동작구 흑석로 84", lat = 37.5048, lng = 126.957),
                home = home,
                keywords = listOf("초밥", "파스타"),
            ),
            actions = DepartureActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}),
        )
    }
}
