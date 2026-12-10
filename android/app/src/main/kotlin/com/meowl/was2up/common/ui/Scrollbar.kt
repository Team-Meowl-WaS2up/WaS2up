package com.meowl.was2up.common.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 목록 오른쪽 가장자리에 항상 보이는 스크롤바. 항목 높이가 달라 위치는 항목 개수 기준 근사값이다.
 * 목록이 한 화면에 다 들어오면 그리지 않는다.
 */
fun Modifier.verticalScrollbar(
    state: LazyListState,
    color: Color = Color(0x66000000),
    width: Dp = 4.dp,
    minThumbHeight: Dp = 24.dp,
): Modifier = drawWithContent {
    drawContent()
    val info = state.layoutInfo
    val total = info.totalItemsCount
    val visible = info.visibleItemsInfo
    if (total == 0 || visible.isEmpty() || visible.size >= total && info.viewportEndOffset >= visible.last().offset + visible.last().size) return@drawWithContent
    val viewport = size.height
    val firstIndex = visible.first().index
    val first = visible.first()
    // 첫 보이는 항목이 얼마나 지나갔는지까지 반영해 부드럽게 움직이게 한다.
    val partial = if (first.size > 0) (-first.offset).coerceAtLeast(0).toFloat() / first.size else 0f
    val thumbFraction = (visible.size.toFloat() / total).coerceIn(0.05f, 1f)
    val thumbHeight = (viewport * thumbFraction).coerceAtLeast(minThumbHeight.toPx())
    val progress = ((firstIndex + partial) / (total - visible.size).coerceAtLeast(1)).coerceIn(0f, 1f)
    val top = (viewport - thumbHeight) * progress
    drawRoundRect(
        color = color,
        topLeft = Offset(size.width - width.toPx() - 2.dp.toPx(), top),
        size = Size(width.toPx(), thumbHeight),
        cornerRadius = CornerRadius(width.toPx() / 2),
    )
}
