package com.meowl.was2up.recommendation.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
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
)

/**
 * 추천 역을 카카오맵에 순위 표시로 보인다(FR-R-05). 참여자 출발지는 개인 위치라 지도에 찍지 않는다.
 * 지도를 못 띄우면(키 없음, 인증 실패, 네트워크) 안내 문구로 바꾸고, 순위 목록은 시트에서 그대로 볼 수 있다(NFR-06).
 */
@Composable
fun StationMap(
    pins: List<StationPin>,
    selectedRank: Int,
    onPinClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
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
                        (label.tag as? Int)?.let { currentOnPinClick(it) }
                        true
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
    // 처음에는 모든 역이 보이게, 그다음부터는 고른 역으로 카메라를 옮긴다.
    var fitted by remember { mutableStateOf(false) }
    LaunchedEffect(kakaoMap, pins, selectedRank) {
        val map = kakaoMap ?: return@LaunchedEffect
        drawPins(map, pins, selectedRank, pinStyles)
        if (!fitted && pins.size > 1) {
            map.moveCamera(CameraUpdateFactory.fitMapPoints(pins.map { LatLng.from(it.lat, it.lng) }.toTypedArray(), FIT_PADDING_PX))
            fitted = true
        } else {
            pins.firstOrNull { it.rank == selectedRank }?.let {
                map.moveCamera(CameraUpdateFactory.newCenterPosition(LatLng.from(it.lat, it.lng), STATION_ZOOM_LEVEL))
            }
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

private fun drawPins(map: KakaoMap, pins: List<StationPin>, selectedRank: Int, styles: PinStyles) {
    val manager = map.labelManager ?: return
    val layer = manager.layer ?: return
    val normal = manager.addLabelStyles(styles.normal)
    val selected = manager.addLabelStyles(styles.selected)
    layer.removeAll()
    pins.forEach { pin ->
        val isSelected = pin.rank == selectedRank
        layer.addLabel(
            LabelOptions.from(LatLng.from(pin.lat, pin.lng))
                .setStyles(if (isSelected) selected else normal)
                .setTexts(LabelTextBuilder().setTexts(pin.label))
                .setRank(if (isSelected) Long.MAX_VALUE else (pins.size - pin.rank).toLong())
                .setClickable(true)
                .setTag(pin.rank),
        )
    }
}

private class PinStyles(val normal: LabelStyles, val selected: LabelStyles)

/** 순위 표시 모양. 색은 테마에서 가져와 다크 모드에도 맞춘다. 고른 역은 햇살 색으로 크게 보인다. */
@Composable
private fun rememberPinStyles(): PinStyles {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val primary = colors.primary.toArgb()
    val tertiary = colors.tertiary.toArgb()
    val ring = colors.surface.toArgb()
    val text = colors.onSurface.toArgb()
    return remember(primary, tertiary, ring, text, density) {
        with(density) {
            val textSize = Dimens.MapLabelText.toPx().roundToInt()
            val stroke = Dimens.MapLabelTextStroke.roundToPx()
            fun style(fill: Int, size: Dp) = LabelStyles.from(
                LabelStyle.from(pinBitmap(size.roundToPx(), fill, ring, Dimens.MapPinRing.roundToPx()))
                    .setTextStyles(textSize, text, stroke, ring)
                    .setAnchorPoint(0.5f, 0.5f),
            )
            PinStyles(normal = style(primary, Dimens.MapPinSize), selected = style(tertiary, Dimens.MapPinSelectedSize))
        }
    }
}

/** 테두리가 있는 동그라미 핀. 그림 파일 없이 그려서 테마 색을 그대로 쓴다. */
private fun pinBitmap(sizePx: Int, fill: Int, ring: Int, ringPx: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val radius = sizePx / 2f
    paint.color = ring
    canvas.drawCircle(radius, radius, radius, paint)
    paint.color = fill
    canvas.drawCircle(radius, radius, radius - ringPx, paint)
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
