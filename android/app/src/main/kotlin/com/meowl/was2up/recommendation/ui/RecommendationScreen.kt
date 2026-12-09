package com.meowl.was2up.recommendation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowl.was2up.R
import com.meowl.was2up.appointment.data.SavedRecommendation
import com.meowl.was2up.appointment.data.SavedRestaurant
import com.meowl.was2up.common.ui.EmptyContent
import com.meowl.was2up.common.ui.ErrorContent
import com.meowl.was2up.common.ui.LoadingContent
import com.meowl.was2up.common.ui.Was2upTopBar
import com.meowl.was2up.common.ui.theme.Dimens
import com.meowl.was2up.common.ui.theme.Was2upTheme
import kotlinx.coroutines.launch
import java.time.Instant

/** 카카오 카테고리 "음식점 > 일식 > 초밥"에서 마지막 단계만 보인다. */
private const val CATEGORY_SEPARATOR = ">"

/**
 * SCR-07 추천 결과. 위에는 추천 역을 순위로 찍은 카카오맵(FR-R-05), 아래에는 순위 시트가 있다.
 * 시트에서 역을 고르면 지도가 그 역으로 움직이고, 그 역 근처 음식점 목록이 펼쳐진다(FR-R-07).
 * 상태 처리는 [RecommendationViewModel]이 한다.
 */
@Composable
fun RecommendationScreen(
    onBack: () -> Unit,
    viewModel: RecommendationViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RecommendationContent(state = state, onBack = onBack, onRetry = viewModel::load, onRerun = viewModel::rerun)
}

@Composable
fun RecommendationContent(
    state: RecommendationUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onRerun: () -> Unit,
) {
    Scaffold(
        topBar = { Was2upTopBar(title = stringResource(R.string.recommendation_title), onBack = onBack) },
    ) { innerPadding ->
        val modifier = Modifier.padding(innerPadding)
        when (state) {
            RecommendationUiState.Loading -> LoadingContent(modifier)
            is RecommendationUiState.Failed -> ErrorContent(stringResource(state.error.messageRes), onRetry, modifier)
            RecommendationUiState.NoCandidates -> EmptyContent(stringResource(R.string.recommendation_no_candidates), modifier)
            is RecommendationUiState.NotEnoughStartPoints -> EmptyContent(
                message = notEnoughMessage(state),
                modifier = modifier,
                action = { RerunButton(onRerun) },
            )
            is RecommendationUiState.Result -> ResultContent(state, onRerun, modifier)
        }
    }
}

@Composable
private fun notEnoughMessage(state: RecommendationUiState.NotEnoughStartPoints): String {
    val names = state.missingNicknames.map { it ?: stringResource(R.string.appointment_no_nickname) }
    return if (names.isEmpty()) {
        stringResource(R.string.recommendation_not_enough)
    } else {
        stringResource(R.string.recommendation_not_enough_with_names, names.joinToString(", "))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResultContent(state: RecommendationUiState.Result, onRerun: () -> Unit, modifier: Modifier) {
    val stations = state.stations
    var selectedRank by rememberSaveable { mutableIntStateOf(stations.firstOrNull()?.rank ?: 1) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val pins = stations.map {
        StationPin(
            rank = it.rank,
            label = stringResource(R.string.recommendation_rank_station, it.rank, it.stationName),
            lat = it.stationLat,
            lng = it.stationLng,
        )
    }

    BottomSheetScaffold(
        scaffoldState = rememberBottomSheetScaffoldState(),
        sheetPeekHeight = Dimens.RankSheetPeekHeight,
        modifier = modifier,
        sheetContent = {
            RankSheet(
                state = state,
                selectedRank = selectedRank,
                onSelect = { selectedRank = it },
                onRerun = onRerun,
                listState = listState,
            )
        },
    ) { sheetPadding ->
        StationMap(
            pins = pins,
            selectedRank = selectedRank,
            onPinClick = { rank ->
                selectedRank = rank
                val index = stations.indexOfFirst { it.rank == rank }
                if (index >= 0) scope.launch { listState.animateScrollToItem(index + 1) }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(sheetPadding),
        )
    }
}

@Composable
private fun RankSheet(
    state: RecommendationUiState.Result,
    selectedRank: Int,
    onSelect: (Int) -> Unit,
    onRerun: () -> Unit,
    listState: LazyListState,
) {
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = Dimens.ScreenPadding, end = Dimens.ScreenPadding, bottom = Dimens.SpacingLg),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingXs)) {
                Text(state.title, style = MaterialTheme.typography.titleLarge)
                if (!state.foodInfoAvailable) {
                    Text(
                        stringResource(R.string.recommendation_food_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        items(state.stations, key = { it.rank }) { station ->
            StationRow(station, isSelected = station.rank == selectedRank, onClick = { onSelect(station.rank) })
        }
        item { RerunButton(onRerun, Modifier.fillMaxWidth()) }
    }
}

/** 순위 한 줄. 고른 역은 강조하고 근처 음식점을 펼쳐 보인다. */
@Composable
private fun StationRow(station: SavedRecommendation, isSelected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isSelected) colors.tertiaryContainer else colors.surfaceContainer,
        contentColor = if (isSelected) colors.onTertiaryContainer else colors.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = isSelected, onClick = onClick, role = Role.Tab),
    ) {
        Column(Modifier.padding(Dimens.SpacingMd), verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingMd)) {
                RankBadge(station.rank, isSelected)
                Column(Modifier.weight(1f)) {
                    Text(station.stationName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.recommendation_distance, station.maxDistanceM / 1000.0, station.gapM / 1000.0),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (isSelected) RestaurantList(station.restaurants)
        }
    }
}

@Composable
private fun RankBadge(rank: Int, isSelected: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = if (isSelected) colors.tertiary else colors.primary,
        contentColor = if (isSelected) colors.onTertiary else colors.onPrimary,
        modifier = Modifier.size(Dimens.RankBadgeSize),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(rank.toString(), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun RestaurantList(restaurants: List<SavedRestaurant>) {
    if (restaurants.isEmpty()) {
        Text(stringResource(R.string.recommendation_no_restaurants), style = MaterialTheme.typography.bodyMedium)
        return
    }
    Column {
        Text(
            stringResource(R.string.recommendation_restaurants_title, restaurants.size),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(bottom = Dimens.SpacingXs),
        )
        restaurants.forEachIndexed { index, restaurant ->
            if (index > 0) HorizontalDivider()
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Dimens.MinTouchTarget),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSm),
            ) {
                Text(restaurant.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                restaurant.category.substringAfterLast(CATEGORY_SEPARATOR).trim().takeIf { it.isNotEmpty() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun RerunButton(onRerun: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = onRerun, modifier = modifier.heightIn(min = Dimens.MinTouchTarget)) {
        Text(stringResource(R.string.recommendation_rerun))
    }
}

@Preview
@Composable
private fun RecommendationResultPreview() {
    val at = Instant.parse("2026-12-14T10:00:00Z")
    val stations = listOf(
        SavedRecommendation(1, "흑석역", 37.5088, 126.9634, 5200.0, 800.0, 2, 0.9, listOf(SavedRestaurant("스시하루", "음식점 > 일식 > 초밥")), at),
        SavedRecommendation(2, "노량진역", 37.5142, 126.9424, 5900.0, 1500.0, 1, 0.7, emptyList(), at),
    )
    Was2upTheme {
        RecommendationContent(
            state = RecommendationUiState.Result(title = "기말 끝나고 저녁", stations = stations),
            onBack = {},
            onRetry = {},
            onRerun = {},
        )
    }
}
