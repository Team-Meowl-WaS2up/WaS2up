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
import android.net.Uri
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Button
import kotlin.math.abs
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
import com.meowl.was2up.appointment.domain.MeetingPlace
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
        placeActions = PlaceActions(
            onPickPlace = viewModel::pickPlace,
            onPickPoi = viewModel::pickPoi,
            onDismiss = viewModel::dismissPlace,
            onConfirmRestaurant = viewModel::confirmRestaurant,
            onClearRestaurant = viewModel::clearRestaurant,
        ),
    )
}

/** 지도 위 가게 카드에서 일어나는 일들. ViewModel의 함수를 그대로 넘긴다. */
data class PlaceActions(
    val onPickPlace: (MeetingPlace) -> Unit = {},
    val onPickPoi: (poiId: String, name: String, lat: Double, lng: Double) -> Unit = { _, _, _, _ -> },
    val onDismiss: () -> Unit = {},
    val onConfirmRestaurant: (MeetingPlace) -> Unit = {},
    val onClearRestaurant: () -> Unit = {},
)

@Composable
fun RecommendationContent(
    state: RecommendationUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onRerun: () -> Unit,
    onConfirm: (Int) -> Unit = {},
    onClearPlace: () -> Unit = {},
    onDismissPlaceError: () -> Unit = {},
    placeActions: PlaceActions = PlaceActions(),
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
            is RecommendationUiState.Result -> ResultContent(state, onRerun, onConfirm, onClearPlace, placeActions, modifier)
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
    placeActions: PlaceActions,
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
    val meetingLabel = state.confirmedRestaurant?.let { stringResource(R.string.recommendation_pin_meeting, it.name) }
    val meetingPin = state.confirmedRestaurant?.let { MeetingPin(meetingLabel.orEmpty(), it.lat, it.lng) }
    val pickedPlace = state.pickedPlace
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
            confirmed = it.stationName == state.confirmedStation,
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
                        placeActions.onDismiss()
                        val index = stations.indexOfFirst { it.rank == rank }
                        if (index >= 0) scope.launch { listState.animateScrollToItem(index + 1) }
                    },
                    restaurants = restaurantPins,
                    selectedRestaurant = selectedRestaurant,
                    onRestaurantClick = { index ->
                        selectedRestaurant = index
                        selectedStation?.restaurants?.getOrNull(index)?.toPlace()?.let(placeActions.onPickPlace)
                    },
                    starts = startPins,
                    meeting = meetingPin,
                    onMeetingClick = {
                        selectedRestaurant = null
                        state.confirmedRestaurant?.let(placeActions.onPickPlace)
                    },
                    onPoiClick = { poiId, name, lat, lng ->
                        selectedRestaurant = null
                        placeActions.onPickPoi(poiId, name, lat, lng)
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                pickedPlace?.let { place ->
                    PlaceCard(
                        place = place,
                        isLookingUp = state.isLookingUp,
                        canDecide = state.isHost,
                        isConfirmed = place.sameSpot(state.confirmedRestaurant),
                        isBusy = state.isConfirming,
                        onClose = {
                            selectedRestaurant = null
                            placeActions.onDismiss()
                        },
                        onConfirm = { placeActions.onConfirmRestaurant(place) },
                        onClear = placeActions.onClearRestaurant,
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
                        placeActions.onDismiss()
                    },
                    selectedRestaurant = selectedRestaurant,
                    onSelectRestaurant = { index ->
                        if (selectedRestaurant == index) {
                            selectedRestaurant = null
                            placeActions.onDismiss()
                        } else {
                            selectedRestaurant = index
                            selectedStation?.restaurants?.getOrNull(index)?.toPlace()?.let(placeActions.onPickPlace)
                        }
                    },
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

private fun SavedRestaurant.toPlace(): MeetingPlace? {
    val la = lat ?: return null
    val ln = lng ?: return null
    return MeetingPlace(name, category, address, la, ln, placeUrl)
}

/** 같은 가게인지. 이름과 위치(약 1m)로 본다. 지도에서 누른 위치는 가게 좌표와 조금 달라서 이름이 같고 가까우면 같은 가게로 본다. */
private fun MeetingPlace.sameSpot(other: MeetingPlace?): Boolean =
    other != null && name == other.name && abs(lat - other.lat) < SAME_SPOT_DEGREES && abs(lng - other.lng) < SAME_SPOT_DEGREES

private const val SAME_SPOT_DEGREES = 0.001

/**
 * 지도에서 고른 가게의 이름·분류·주소와 카카오맵 링크. 리뷰와 평점은 카카오맵에서 본다. 지도를 덜 가리게 작게 둔다.
 * 주선자에게는 오른쪽 아래에 "여기서 만나기"(이미 정한 가게면 "약속 식당 해제")가 보인다.
 */
@Composable
private fun PlaceCard(
    place: MeetingPlace,
    isLookingUp: Boolean,
    canDecide: Boolean,
    isConfirmed: Boolean,
    isBusy: Boolean,
    onClose: () -> Unit,
    onConfirm: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val category = place.category.substringAfterLast(CATEGORY_SEPARATOR).trim()
    val detail = listOf(category, place.address.trim()).filter { it.isNotEmpty() }.joinToString(stringResource(R.string.common_separator))
    // 링크를 못 찾은 가게도 이름과 위치로 카카오맵을 열 수 있다.
    val link = place.placeUrl.ifBlank { "https://map.kakao.com/link/map/${Uri.encode(place.name)},${place.lat},${place.lng}" }
    StickerCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = Dimens.SpacingMd, top = Dimens.SpacingXs, end = Dimens.SpacingSm, bottom = Dimens.SpacingSm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val title = when {
                    place.name.isNotBlank() -> place.name
                    isLookingUp -> stringResource(R.string.recommendation_place_looking_up)
                    else -> stringResource(R.string.recommendation_place_unknown)
                }
                Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose, modifier = Modifier.size(Dimens.MinTouchTarget)) {
                    Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.common_close))
                }
            }
            if (detail.isNotEmpty()) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { runCatching { uriHandler.openUri(link) } },
                    modifier = Modifier.heightIn(min = Dimens.MinTouchTarget),
                ) {
                    Text(stringResource(R.string.recommendation_open_in_kakao_map))
                }
                Spacer(Modifier.weight(1f))
                // 이름을 못 찾은 가게는 약속 식당으로 정할 수 없다(어디인지 약속 상세에 보일 수 없어서).
                if (canDecide && place.name.isNotBlank()) {
                    if (isConfirmed) {
                        OutlinedButton(onClick = onClear, enabled = !isBusy, modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)) {
                            Text(stringResource(R.string.recommendation_unmeet_here), maxLines = 1, softWrap = false)
                        }
                    } else {
                        Button(
                            onClick = onConfirm,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary,
                            ),
                            modifier = Modifier.heightIn(min = Dimens.MinTouchTarget),
                        ) {
                            Text(stringResource(R.string.recommendation_meet_here), maxLines = 1, softWrap = false)
                        }
                    }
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
