package com.meowl.was2up.recommendation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.meowl.was2up.common.ui.verticalScrollbar
import androidx.compose.ui.res.painterResource
import com.meowl.was2up.common.ui.StickerCard
import com.meowl.was2up.common.ui.toErrorState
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
    RecommendationContent(
        state = state,
        onBack = onBack,
        onRetry = viewModel::load,
        onRerun = viewModel::rerun,
        onConfirm = viewModel::confirmPlace,
        onClearPlace = viewModel::clearPlace,
        onDismissPlaceError = viewModel::dismissPlaceError,
    )
}

@Composable
fun RecommendationContent(
    state: RecommendationUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onRerun: () -> Unit,
    onConfirm: (Int) -> Unit = {},
    onClearPlace: () -> Unit = {},
    onDismissPlaceError: () -> Unit = {},
) {
    val snackbar = remember { SnackbarHostState() }
    val placeError = (state as? RecommendationUiState.Result)?.placeError
    val placeErrorText = placeError?.let { stringResource(it.toErrorState().messageRes) }
    LaunchedEffect(placeError) {
        if (placeErrorText != null) {
            snackbar.showSnackbar(placeErrorText)
            onDismissPlaceError()
        }
    }
    Scaffold(
        topBar = { Was2upTopBar(title = stringResource(R.string.recommendation_title), onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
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
            is RecommendationUiState.Result -> ResultContent(state, onRerun, onConfirm, onClearPlace, modifier)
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
private fun ResultContent(
    state: RecommendationUiState.Result,
    onRerun: () -> Unit,
    onConfirm: (Int) -> Unit,
    onClearPlace: () -> Unit,
    modifier: Modifier,
) {
    val stations = state.stations
    var selectedRank by rememberSaveable { mutableIntStateOf(stations.firstOrNull()?.rank ?: 1) }
    // 지도 핀이나 목록에서 고른 음식점. 역을 바꾸면 해제한다.
    var selectedRestaurant by rememberSaveable { mutableStateOf<Int?>(null) }
    val selectedStation = stations.firstOrNull { it.rank == selectedRank }
    val restaurantPins = selectedStation?.restaurants.orEmpty().mapIndexedNotNull { index, r ->
        val lat = r.lat
        val lng = r.lng
        if (lat != null && lng != null) RestaurantPin(index, r.name, lat, lng) else null
    }
    val noNickname = stringResource(R.string.appointment_no_nickname)
    val startPins = state.starts.map {
        val name = it.nickname ?: noNickname
        StartPin(
            label = name,
            lat = it.lat,
            lng = it.lng,
        )
    }
    val selectedRestaurantInfo = selectedStation?.restaurants?.getOrNull(selectedRestaurant ?: -1)
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val pins = stations.map {
        StationPin(
            rank = it.rank,
            label = stringResource(R.string.recommendation_rank_station, it.rank, it.stationName).let { text ->
                if (it.stationName == state.confirmedStation) stringResource(R.string.recommendation_pin_confirmed, text) else text
            },
            lat = it.stationLat,
            lng = it.stationLng,
        )
    }

    // 지도와 순위 목록을 위아래로 나눠 한 화면에 같이 보인다. 가운데 손잡이를 끌어 비율을 바꾼다.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val totalHeightPx = with(LocalDensity.current) { maxHeight.toPx() }
        var mapFraction by rememberSaveable { mutableFloatStateOf(DEFAULT_MAP_FRACTION) }
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(mapFraction),
            ) {
                StationMap(
                    pins = pins,
                    selectedRank = selectedRank,
                    onPinClick = { rank ->
                        selectedRank = rank
                        selectedRestaurant = null
                        val index = stations.indexOfFirst { it.rank == rank }
                        if (index >= 0) scope.launch { listState.animateScrollToItem(index + 1) }
                    },
                    restaurants = restaurantPins,
                    selectedRestaurant = selectedRestaurant,
                    onRestaurantClick = { selectedRestaurant = it },
                    starts = startPins,
                    modifier = Modifier.fillMaxSize(),
                )
                selectedRestaurantInfo?.let {
                    RestaurantInfoCard(
                        restaurant = it,
                        onClose = { selectedRestaurant = null },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(Dimens.SpacingSm),
                    )
                }
            }
            SplitHandle(
                onDrag = { dy -> mapFraction = (mapFraction + dy / totalHeightPx).coerceIn(MIN_MAP_FRACTION, MAX_MAP_FRACTION) },
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f - mapFraction),
            ) {
                RankSheet(
                    state = state,
                    selectedRank = selectedRank,
                    onSelect = {
                        selectedRank = it
                        selectedRestaurant = null
                    },
                    selectedRestaurant = selectedRestaurant,
                    onSelectRestaurant = { selectedRestaurant = if (selectedRestaurant == it) null else it },
                    onConfirm = onConfirm,
                    onClearPlace = onClearPlace,
                    onRerun = onRerun,
                    listState = listState,
                )
            }
        }
    }
}

/** 지도와 목록 사이의 손잡이. 위아래로 끌면 두 영역의 크기가 바뀐다. */
@Composable
private fun SplitHandle(onDrag: (Float) -> Unit) {
    val description = stringResource(R.string.recommendation_resize_handle)
    Box(
        Modifier
            .fillMaxWidth()
            .height(Dimens.SplitHandleHeight)
            .background(MaterialTheme.colorScheme.surface)
            .draggable(orientation = Orientation.Vertical, state = rememberDraggableState(onDrag))
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = Dimens.SplitHandleWidth, height = Dimens.SplitHandleThickness)
                .background(MaterialTheme.colorScheme.outline, CircleShape),
        )
    }
}

/** 처음에는 지도가 위쪽 절반, 목록이 아래쪽 절반이다. */
private const val DEFAULT_MAP_FRACTION = 0.5f
private const val MIN_MAP_FRACTION = 0.2f
private const val MAX_MAP_FRACTION = 0.75f

@Composable
private fun RankSheet(
    state: RecommendationUiState.Result,
    selectedRank: Int,
    onSelect: (Int) -> Unit,
    selectedRestaurant: Int?,
    onSelectRestaurant: (Int) -> Unit,
    onConfirm: (Int) -> Unit,
    onClearPlace: () -> Unit,
    onRerun: () -> Unit,
    listState: LazyListState,
) {
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = Dimens.ScreenPadding, end = Dimens.ScreenPadding, bottom = Dimens.SpacingLg),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm),
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollbar(listState),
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
            StationRow(
                station = station,
                isSelected = station.rank == selectedRank,
                onClick = { onSelect(station.rank) },
                isConfirmed = station.stationName == state.confirmedStation,
                canDecide = state.isHost,
                isConfirming = state.isConfirming,
                selectedRestaurant = selectedRestaurant,
                onSelectRestaurant = onSelectRestaurant,
                onConfirm = { onConfirm(station.rank) },
                onClearPlace = onClearPlace,
            )
        }
        item { RerunButton(onRerun, Modifier.fillMaxWidth()) }
    }
}

/** 순위 한 줄. 고른 역은 강조하고 근처 음식점을 펼쳐 보인다. */
@Composable
private fun StationRow(
    station: SavedRecommendation,
    isSelected: Boolean,
    onClick: () -> Unit,
    isConfirmed: Boolean,
    canDecide: Boolean,
    isConfirming: Boolean,
    selectedRestaurant: Int?,
    onSelectRestaurant: (Int) -> Unit,
    onConfirm: () -> Unit,
    onClearPlace: () -> Unit,
) {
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
                    if (isConfirmed) {
                        Text(
                            stringResource(R.string.recommendation_confirmed),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.tertiary,
                        )
                    }
                    Text(
                        stringResource(R.string.recommendation_distance, station.maxDistanceM / 1000.0, station.gapM / 1000.0),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (isSelected) {
                PlaceDecision(isConfirmed, canDecide, isConfirming, onConfirm, onClearPlace)
                RestaurantList(station.restaurants, selectedRestaurant, onSelectRestaurant)
            }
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

/** 주선자는 이 역을 약속 장소로 정하거나 해제한다. 다른 참여자에게는 아무것도 보이지 않는다. */
@Composable
private fun PlaceDecision(
    isConfirmed: Boolean,
    canDecide: Boolean,
    isConfirming: Boolean,
    onConfirm: () -> Unit,
    onClearPlace: () -> Unit,
) {
    if (!canDecide) return
    if (isConfirmed) {
        OutlinedButton(
            onClick = onClearPlace,
            enabled = !isConfirming,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.MinTouchTarget),
        ) {
            Text(stringResource(R.string.recommendation_unconfirm))
        }
    } else {
        Button(
            onClick = onConfirm,
            enabled = !isConfirming,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.MinTouchTarget),
        ) {
            Text(stringResource(R.string.recommendation_confirm))
        }
    }
}

@Composable
private fun RestaurantList(restaurants: List<SavedRestaurant>, selectedIndex: Int?, onSelect: (Int) -> Unit) {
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
            val isSelected = index == selectedIndex
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Dimens.MinTouchTarget)
                    .selectable(selected = isSelected, onClick = { onSelect(index) }, role = Role.Button),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSm),
            ) {
                Text(
                    restaurant.name,
                    style = if (isSelected) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                restaurant.category.substringAfterLast(CATEGORY_SEPARATOR).trim().takeIf { it.isNotEmpty() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** 지도에서 고른 음식점의 이름·분류·주소와 카카오맵 링크. 리뷰와 평점은 카카오맵에서 본다. 지도를 덜 가리게 작게 둔다. */
@Composable
private fun RestaurantInfoCard(restaurant: SavedRestaurant, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    val category = restaurant.category.substringAfterLast(CATEGORY_SEPARATOR).trim()
    val detail = listOf(category, restaurant.address.trim()).filter { it.isNotEmpty() }.joinToString(stringResource(R.string.common_separator))
    StickerCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = Dimens.SpacingMd, top = Dimens.SpacingXs, end = Dimens.SpacingXs, bottom = Dimens.SpacingXs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(restaurant.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose, modifier = Modifier.size(Dimens.MinTouchTarget)) {
                    Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.common_close))
                }
            }
            if (detail.isNotEmpty()) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (restaurant.placeUrl.isNotBlank()) {
                TextButton(
                    onClick = { runCatching { uriHandler.openUri(restaurant.placeUrl) } },
                    modifier = Modifier.heightIn(min = Dimens.MinTouchTarget),
                ) {
                    Text(stringResource(R.string.recommendation_open_in_kakao_map))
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
