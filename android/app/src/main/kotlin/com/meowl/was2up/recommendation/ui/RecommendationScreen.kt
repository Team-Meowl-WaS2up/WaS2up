package com.meowl.was2up.recommendation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowl.was2up.R
import com.meowl.was2up.appointment.data.SavedRecommendation
import com.meowl.was2up.common.ui.EmptyContent
import com.meowl.was2up.common.ui.ErrorContent
import com.meowl.was2up.common.ui.LoadingContent
import com.meowl.was2up.common.ui.StickerCard
import com.meowl.was2up.common.ui.Was2upTopBar
import com.meowl.was2up.common.ui.theme.Dimens

private const val PREVIEW_RESTAURANTS = 5

/**
 * SCR-07 추천 결과. 지금은 순위·거리·식당을 목록으로 보여 주는 기본 화면이고,
 * 카카오맵과 순위 시트(FR-R-05, FR-R-07)는 Y6에서 이 화면을 바꿔 붙인다. 상태 처리는 [RecommendationViewModel]이 한다.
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
                action = { Button(onClick = onRerun, modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)) { Text(stringResource(R.string.recommendation_rerun)) } },
            )
            is RecommendationUiState.Result -> ResultList(state, onRerun, modifier)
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

@Composable
private fun ResultList(state: RecommendationUiState.Result, onRerun: () -> Unit, modifier: Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(Dimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpacingMd),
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
        itemsIndexed(state.stations) { _, station -> StationCard(station) }
        item {
            Button(
                onClick = onRerun,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Dimens.MinTouchTarget),
            ) { Text(stringResource(R.string.recommendation_rerun)) }
        }
    }
}

@Composable
private fun StationCard(station: SavedRecommendation) {
    StickerCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Dimens.SpacingMd), verticalArrangement = Arrangement.spacedBy(Dimens.SpacingXs)) {
            Text(
                stringResource(R.string.recommendation_rank_station, station.rank, station.stationName),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(R.string.recommendation_distance, (station.maxDistanceM / 1000.0), (station.gapM / 1000.0)),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (station.restaurants.isNotEmpty()) {
                Text(
                    stringResource(R.string.recommendation_restaurants, station.restaurants.take(PREVIEW_RESTAURANTS).joinToString(", ") { it.name }),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
