package com.meowl.was2up.recommendation.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kakao.vectormap.KakaoMap
import com.kakao.vectormap.KakaoMapReadyCallback
import com.kakao.vectormap.LatLng
import com.kakao.vectormap.MapLifeCycleCallback
import com.kakao.vectormap.MapView
import com.kakao.vectormap.camera.CameraUpdateFactory
import com.kakao.vectormap.label.LabelLayer
import com.kakao.vectormap.label.LabelOptions
import com.kakao.vectormap.label.LabelStyle
import com.kakao.vectormap.label.LabelStyles
import com.kakao.vectormap.label.LabelTextBuilder
import com.meowl.was2up.R
import com.meowl.was2up.common.ui.theme.Dimens
import kotlin.math.roundToInt

/** 역 한 곳을 고르면 이 확대 수준으로 보여 준다(카카오맵 레벨, 클수록 가깝다). */
private const val STATION_ZOOM_LEVEL = 15

/** 처음 열 때 모든 역이 들어오게 화면 가장자리에 두는 여백(px). */
private const val FIT_PADDING_PX = 160

/** 지도에 찍는 추천 역 하나. [label]은 "1위 흑석역"처럼 지도에 그대로 보인다. */
data class StationPin(
    val rank: Int,
    val label: String,
    val lat: Double,
    val lng: Double,
    /** 약속 장소로 확정된 역. 고르는 중인 역(주황 동그라미)과 달리 초록 별로 그린다. */
    val confirmed: Boolean = false,
)

/** 고른 역 근처 음식점 하나. [index]는 그 역의 음식점 목록에서의 위치다. */
data class RestaurantPin(
    val index: Int,
    val name: String,
    val lat: Double,
    val lng: Double,
)

/** 지도에 찍는 참여자 출발지 하나. [label]은 "은송 출발"처럼 그대로 보인다. */
data class StartPin(
    val label: String,
    val lat: Double,
    val lng: Double,
)

/** 주선자가 정한 약속 식당. 지도에서 가장 눈에 띄게 찍는다. */
data class MeetingPin(
    val label: String,
    val lat: Double,
    val lng: Double,
)

/** 핀을 눌러 알아내려고 라벨에 붙이는 표식. */
private sealed interface PinTag {
    data class Station(val rank: Int) : PinTag

    data class Restaurant(val index: Int) : PinTag

    data object Meeting : PinTag
}

/**
 * 추천 역을 카카오맵에 순위 표시로 보이고, 고른 역 근처 음식점을 작은 핀으로 보인다(FR-R-05, FR-R-07).
 * 참여자 출발지도 함께 찍어, 추천 역이 왜 그 자리인지 한눈에 보이게 한다(집 주소는 나오지 않는다).
 * 확대·축소 버튼을 따로 둔 이유: 핀치는 에뮬레이터나 시트 위에서 잘 안 먹히는 경우가 있어 항상 쓸 수 있는 수단이 필요하다.
 * 지도를 못 띄우면(키 없음, 인증 실패, 네트워크) 안내 문구로 바꾸고, 순위 목록은 시트에서 그대로 볼 수 있다(NFR-06).
 */
@Composable
fun StationMap(
    pins: List<StationPin>,
    selectedRank: Int,
    onPinClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    restaurants: List<RestaurantPin> = emptyList(),
    selectedRestaurant: Int? = null,
    onRestaurantClick: (Int) -> Unit = {},
    starts: List<StartPin> = emptyList(),
    meeting: MeetingPin? = null,
    /** 약속 식당 별을 눌렀다. 별이 아래 핀을 덮고 있어도 눌러서 해제할 수 있어야 한다. */
    onMeetingClick: () -> Unit = {},
    /** 우리 핀이 아닌 지도 위 가게를 눌렀다. 카카오 장소 ID, 지도에 적힌 이름, 누른 위치가 온다. */
    onPoiClick: (poiId: String, name: String, lat: Double, lng: Double) -> Unit = { _, _, _, _ -> },
) {
    if (LocalInspectionMode.current) {
        MapMessage(stringResource(R.string.recommendation_map_preview), modifier)
        return
    }
    var mapFailed by remember { mutableStateOf(false) }
    if (mapFailed) {
        MapMessage(stringResource(R.string.recommendation_map_error), modifier)
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnPinClick by rememberUpdatedState(onPinClick)
    val currentOnRestaurantClick by rememberUpdatedState(onRestaurantClick)
    val currentOnMeetingClick by rememberUpdatedState(onMeetingClick)
    val currentOnPoiClick by rememberUpdatedState(onPoiClick)
    var kakaoMap by remember { mutableStateOf<KakaoMap?>(null) }
    val mapView = remember { MapView(context) }

    DisposableEffect(mapView, lifecycleOwner) {
        mapView.start(
            object : MapLifeCycleCallback() {
                override fun onMapDestroy() {
                    kakaoMap = null
                }

                override fun onMapError(error: Exception) {
                    mapFailed = true
                }
            },
            object : KakaoMapReadyCallback() {
                override fun onMapReady(map: KakaoMap) {
                    map.setOnLabelClickListener { _, _, label ->
                        when (val tag = label.tag) {
                            is PinTag.Station -> currentOnPinClick(tag.rank)
                            is PinTag.Restaurant -> currentOnRestaurantClick(tag.index)
                            PinTag.Meeting -> currentOnMeetingClick()
                        }
                        true
                    }
                    map.setPoiClickable(true)
                    // 지도의 가게 글씨나 아이콘을 누르면 Poi에 장소 ID와 지도에 적힌 이름이 함께 온다.
                    map.setOnMapClickListener { _, position, _, poi ->
                        if (poi.isPoi && poi.name.isNotBlank()) {
                            currentOnPoiClick(poi.poiId.orEmpty(), poi.name, position.latitude, position.longitude)
                        }
                    }
                    kakaoMap = map
                }

                override fun getPosition(): LatLng =
                    pins.firstOrNull { it.rank == selectedRank }?.let { LatLng.from(it.lat, it.lng) } ?: super.getPosition()
            },
        )
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.resume()
                Lifecycle.Event.ON_PAUSE -> mapView.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.finish()
        }
    }

    val pinStyles = rememberPinStyles()
    // 스타일은 지도마다 한 번만 등록한다. 그릴 때마다 등록하면 고른 역을 바꿀 때마다 쌓인다.
    val registered = remember(kakaoMap, pinStyles) { kakaoMap?.labelManager?.let { pinStyles.register(it) } }

    LaunchedEffect(registered, pins, selectedRank, restaurants, selectedRestaurant, starts, meeting) {
        val map = kakaoMap ?: return@LaunchedEffect
        val styles = registered ?: return@LaunchedEffect
        val layer = map.labelManager?.layer ?: return@LaunchedEffect
        drawPins(layer, pins, selectedRank, restaurants, selectedRestaurant, starts, meeting, styles)
    }

    // 처음에는 모든 역이 보이게, 그다음부터는 고른 역으로 카메라를 옮긴다.
    var fitted by remember { mutableStateOf(false) }
    LaunchedEffect(kakaoMap, pins, selectedRank) {
        val map = kakaoMap ?: return@LaunchedEffect
        if (!fitted && pins.size > 1) {
            val all = pins.map { LatLng.from(it.lat, it.lng) } + starts.map { LatLng.from(it.lat, it.lng) }
            map.moveCamera(CameraUpdateFactory.fitMapPoints(all.toTypedArray(), FIT_PADDING_PX))
            fitted = true
        } else {
            pins.firstOrNull { it.rank == selectedRank }?.let {
                map.moveCamera(CameraUpdateFactory.newCenterPosition(LatLng.from(it.lat, it.lng), STATION_ZOOM_LEVEL))
            }
        }
    }
    // 약속 식당을 정하면 그 위치로 옮겨 정해진 것이 바로 보이게 한다.
    LaunchedEffect(kakaoMap, meeting) {
        val map = kakaoMap ?: return@LaunchedEffect
        meeting?.let { map.moveCamera(CameraUpdateFactory.newCenterPosition(LatLng.from(it.lat, it.lng))) }
    }
    // 음식점을 고르면 확대 수준은 그대로 두고 그 위치로만 옮긴다.
    LaunchedEffect(kakaoMap, selectedRestaurant) {
        val map = kakaoMap ?: return@LaunchedEffect
        restaurants.firstOrNull { it.index == selectedRestaurant }?.let {
            map.moveCamera(CameraUpdateFactory.newCenterPosition(LatLng.from(it.lat, it.lng)))
        }
    }

    Box(modifier) {
        AndroidView(factory = { mapView }, modifier = Modifier.matchParentSize())
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(Dimens.SpacingSm),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Dimens.SpacingSm),
        ) {
            ZoomButton(R.drawable.ic_zoom_in, R.string.recommendation_zoom_in) { kakaoMap?.moveCamera(CameraUpdateFactory.zoomIn()) }
            ZoomButton(R.drawable.ic_zoom_out, R.string.recommendation_zoom_out) { kakaoMap?.moveCamera(CameraUpdateFactory.zoomOut()) }
        }
    }
}

@Composable
private fun ZoomButton(iconRes: Int, descriptionRes: Int, onClick: () -> Unit) {
    val description = stringResource(descriptionRes)
    FilledTonalIconButton(
        onClick = onClick,
        shape = CircleShape,
        modifier = Modifier
            .size(Dimens.MinTouchTarget)
            .semantics { contentDescription = description },
    ) {
        Icon(androidx.compose.ui.res.painterResource(iconRes), contentDescription = null)
    }
}

private fun drawPins(
    layer: LabelLayer,
    pins: List<StationPin>,
    selectedRank: Int,
    restaurants: List<RestaurantPin>,
    selectedRestaurant: Int?,
    starts: List<StartPin>,
    meeting: MeetingPin?,
    styles: RegisteredStyles,
) {
    layer.removeAll()
    meeting?.let {
        layer.addLabel(
            LabelOptions.from(LatLng.from(it.lat, it.lng))
                .setStyles(styles.meeting)
                .setTexts(LabelTextBuilder().setTexts(it.label))
                .setRank(Long.MAX_VALUE)
                .setClickable(true)
                .setTag(PinTag.Meeting),
        )
    }
    starts.forEach { s ->
        layer.addLabel(
            LabelOptions.from(LatLng.from(s.lat, s.lng))
                .setStyles(styles.start)
                .setTexts(LabelTextBuilder().setTexts(s.label))
                .setRank(1L),
        )
    }
    // 음식점은 역보다 아래에 그려 역 핀을 가리지 않게 한다.
    restaurants.forEach { r ->
        val isSelected = r.index == selectedRestaurant
        val options = LabelOptions.from(LatLng.from(r.lat, r.lng))
            .setStyles(if (isSelected) styles.restaurantSelected else styles.restaurant)
            .setRank(if (isSelected) Long.MAX_VALUE - 1 else 0L)
            .setClickable(true)
            .setTag(PinTag.Restaurant(r.index))
        layer.addLabel(if (isSelected) options.setTexts(LabelTextBuilder().setTexts(r.name)) else options)
    }
    pins.forEach { pin ->
        val isSelected = pin.rank == selectedRank
        layer.addLabel(
            LabelOptions.from(LatLng.from(pin.lat, pin.lng))
                .setStyles(if (pin.confirmed) styles.confirmedStation else if (isSelected) styles.selected else styles.normal)
                .setTexts(LabelTextBuilder().setTexts(pin.label))
                .setRank(if (isSelected || pin.confirmed) Long.MAX_VALUE - 2 else (pins.size - pin.rank).toLong() + 1)
                .setClickable(true)
                .setTag(PinTag.Station(pin.rank)),
        )
    }
}

private class RegisteredStyles(
    val normal: com.kakao.vectormap.label.LabelStyles,
    val selected: com.kakao.vectormap.label.LabelStyles,
    val restaurant: com.kakao.vectormap.label.LabelStyles,
    val restaurantSelected: com.kakao.vectormap.label.LabelStyles,
    val start: com.kakao.vectormap.label.LabelStyles,
    val meeting: com.kakao.vectormap.label.LabelStyles,
    val confirmedStation: com.kakao.vectormap.label.LabelStyles,
)

private class PinStyles(
    val normal: LabelStyles,
    val selected: LabelStyles,
    val restaurant: LabelStyles,
    val restaurantSelected: LabelStyles,
    val start: LabelStyles,
    val meeting: LabelStyles,
    val confirmedStation: LabelStyles,
) {
    fun register(manager: com.kakao.vectormap.label.LabelManager): RegisteredStyles? {
        return RegisteredStyles(
            normal = manager.addLabelStyles(normal) ?: return null,
            selected = manager.addLabelStyles(selected) ?: return null,
            restaurant = manager.addLabelStyles(restaurant) ?: return null,
            restaurantSelected = manager.addLabelStyles(restaurantSelected) ?: return null,
            start = manager.addLabelStyles(start) ?: return null,
            meeting = manager.addLabelStyles(meeting) ?: return null,
            confirmedStation = manager.addLabelStyles(confirmedStation) ?: return null,
        )
    }
}

/**
 * 핀 모양. 색은 테마에서 가져와 다크 모드에도 맞춘다.
 * 고른 역은 감 주황으로 크게, 음식점은 작은 하늘색 점이고 고르면 커지며 이름이 붙는다.
 */
@Composable
private fun rememberPinStyles(): PinStyles {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val primary = colors.primary.toArgb()
    val tertiary = colors.tertiary.toArgb()
    val secondary = colors.secondary.toArgb()
    val startColor = colors.error.toArgb()
    val ring = colors.surface.toArgb()
    val text = colors.onSurface.toArgb()
    return remember(primary, tertiary, secondary, startColor, ring, text, density) {
        with(density) {
            val textSize = Dimens.MapLabelText.toPx().roundToInt()
            val stroke = Dimens.MapLabelTextStroke.roundToPx()
            fun style(fill: Int, size: Dp, withText: Boolean = true, star: Boolean = false): LabelStyles {
                val px = size.roundToPx()
                val base = LabelStyle.from(pinBitmap(px, fill, ring, Dimens.MapPinRing.roundToPx(), star))
                    .setAnchorPoint(0.5f, 0.5f)
                return LabelStyles.from(if (withText) base.setTextStyles(textSize, text, stroke, ring) else base)
            }
            PinStyles(
                normal = style(primary, Dimens.MapPinSize),
                selected = style(tertiary, Dimens.MapPinSelectedSize),
                restaurant = style(secondary, Dimens.MapRestaurantPinSize, withText = false),
                restaurantSelected = style(secondary, Dimens.MapRestaurantPinSelectedSize),
                start = style(startColor, Dimens.MapStartPinSize),
                // 확정된 것은 별 모양이다: 역은 초록, 식당은 빨강. 고르는 중인 것(주황 동그라미)과 모양부터 다르다.
                meeting = style(startColor, Dimens.MapMeetingPinSize, star = true),
                confirmedStation = style(primary, Dimens.MapMeetingPinSize, star = true),
            )
        }
    }
}

/** 핀 둘레의 그림자 여백. 앵커가 가운데라 사방에 같게 둔다. */
private const val SHADOW_PAD_FRACTION = 0.15f

private fun lighten(color: Int, f: Float): Int = android.graphics.Color.rgb(
    (android.graphics.Color.red(color) + (255 - android.graphics.Color.red(color)) * f).toInt(),
    (android.graphics.Color.green(color) + (255 - android.graphics.Color.green(color)) * f).toInt(),
    (android.graphics.Color.blue(color) + (255 - android.graphics.Color.blue(color)) * f).toInt(),
)

private fun darken(color: Int, f: Float): Int = android.graphics.Color.rgb(
    (android.graphics.Color.red(color) * (1 - f)).toInt(),
    (android.graphics.Color.green(color) * (1 - f)).toInt(),
    (android.graphics.Color.blue(color) * (1 - f)).toInt(),
)

/**
 * 입체감 있는 핀을 그린다: 아래로 드리운 그림자, 밝은 테두리, 왼쪽 위에서 빛을 받는 둥근 면, 반짝이는 하이라이트.
 * [star]면 별, 아니면 동그라미다. 그림 파일 없이 그려서 테마 색을 그대로 쓴다.
 */
private fun pinBitmap(sizePx: Int, fill: Int, ring: Int, ringPx: Int, star: Boolean = false): Bitmap {
    val pad = (sizePx * SHADOW_PAD_FRACTION).toInt()
    val total = sizePx + pad * 2
    val bitmap = Bitmap.createBitmap(total, total, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val c = total / 2f
    val r = sizePx / 2f
    fun shape(radius: Float, cy: Float = c): android.graphics.Path {
        val path = android.graphics.Path()
        if (!star) {
            path.addCircle(c, cy, radius, android.graphics.Path.Direction.CW)
        } else {
            for (i in 0 until 10) {
                val rr = if (i % 2 == 0) radius else radius * 0.45f
                val a = Math.PI / 5 * i - Math.PI / 2
                val x = c + (rr * Math.cos(a)).toFloat()
                val y = cy + (rr * Math.sin(a)).toFloat() + if (i == 0) 0f else 0f
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
        }
        return path
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.strokeJoin = Paint.Join.ROUND
    // 두께: 아래로 살짝 내린 어두운 같은 모양을 먼저 깐다. 반투명 그림자는 지도 SDK가 회색 덩어리로 그려서 쓰지 않는다.
    paint.color = darken(fill, 0.5f)
    canvas.drawPath(shape(r * 0.95f, c + pad * 0.6f), paint)
    // 테두리: 위는 밝고 아래는 어두운 그라데이션으로 두께가 느껴지게 한다.
    paint.shader = android.graphics.LinearGradient(c, c - r, c, c + r, lighten(ring, 0.3f), darken(ring, 0.12f), android.graphics.Shader.TileMode.CLAMP)
    canvas.drawPath(shape(r), paint)
    // 면: 왼쪽 위가 밝고 가장자리로 갈수록 어두운 방사형 그라데이션.
    paint.shader = android.graphics.RadialGradient(
        c - r * 0.35f, c - r * 0.4f, r * 1.25f,
        intArrayOf(lighten(fill, 0.4f), fill, darken(fill, 0.22f)),
        floatArrayOf(0f, 0.55f, 1f),
        android.graphics.Shader.TileMode.CLAMP,
    )
    canvas.drawPath(shape(r - ringPx), paint)
    // 하이라이트: 왼쪽 위의 작은 반사광.
    paint.shader = android.graphics.RadialGradient(
        c - r * 0.3f, c - r * 0.35f, r * 0.45f,
        android.graphics.Color.argb(170, 255, 255, 255), android.graphics.Color.argb(0, 255, 255, 255),
        android.graphics.Shader.TileMode.CLAMP,
    )
    canvas.drawCircle(c - r * 0.3f, c - r * 0.35f, r * 0.45f, paint)
    return bitmap
}

@Composable
private fun MapMessage(text: String, modifier: Modifier) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainer), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(Dimens.ScreenPadding),
        )
    }
}
