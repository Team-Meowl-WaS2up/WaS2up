package com.meowl.was2up.place

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowl.was2up.R
import com.meowl.was2up.common.ui.StateContent
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.common.ui.theme.Dimens
import com.meowl.was2up.recommendation.kakao.PlaceResult

/**
 * 주소·장소명 검색 시트. 집 주소 입력과 출발지 입력이 함께 쓴다(FR-U-02, FR-A-08).
 * 고른 결과는 [onSelect]로 넘기고, 닫는 일은 호출한 쪽이 한다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddressSearchSheet(
    onSelect: (PlaceResult) -> Unit,
    onDismiss: () -> Unit,
    viewModel: AddressSearchViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        AddressSearchContent(
            state = state,
            onQueryChange = viewModel::onQueryChange,
            onRetry = viewModel::retry,
            onSelect = onSelect,
        )
    }
}

@Composable
fun AddressSearchContent(
    state: AddressSearchUiState,
    onQueryChange: (String) -> Unit,
    onRetry: () -> Unit,
    onSelect: (PlaceResult) -> Unit,
) {
    Column(
        Modifier
            .navigationBarsPadding()
            .padding(horizontal = Dimens.ScreenPadding),
    ) {
        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            label = { Text(stringResource(R.string.address_search_label)) },
            placeholder = { Text(stringResource(R.string.address_search_placeholder)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp, max = 420.dp)
                .padding(top = Dimens.SpacingSm),
            contentAlignment = Alignment.TopStart,
        ) {
            val results = state.results
            if (results == null) {
                Text(
                    text = stringResource(R.string.address_search_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = Dimens.SpacingMd),
                )
            } else {
                StateContent(
                    state = results,
                    onRetry = onRetry,
                    emptyMessage = stringResource(R.string.address_search_empty),
                ) { places -> ResultList(places, onSelect) }
            }
        }
    }
}

@Composable
private fun ResultList(places: List<PlaceResult>, onSelect: (PlaceResult) -> Unit) {
    LazyColumn {
        items(places) { place ->
            ListItem(
                headlineContent = { Text(place.name) },
                supportingContent = place.address.takeIf { it.isNotBlank() && it != place.name }?.let { { Text(it) } },
                modifier = Modifier
                    .clickable { onSelect(place) }
                    .heightIn(min = Dimens.MinTouchTarget),
            )
            HorizontalDivider()
        }
    }
}

/** 검색 결과를 집 주소로 저장할 때 쓰는 문구: 주소가 있으면 주소, 없으면 장소명. */
fun PlaceResult.displayAddress(): String = address.ifBlank { name }

