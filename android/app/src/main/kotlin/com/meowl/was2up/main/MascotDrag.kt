package com.meowl.was2up.main

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/**
 * 잡아 끄는 친구가 화면 밖으로 나가지 않게 [offset](제자리에서 옮긴 거리)을 잘라 낸다.
 * [home]은 제자리에 있을 때의 영역이다. 아래로는 제자리까지만 내려간다. 그 밑은 약속 패널이다.
 */
fun clampToArea(offset: Offset, home: Rect, areaWidth: Float): Offset = Offset(
    x = offset.x.coerceIn(minOf(-home.left, 0f), maxOf(areaWidth - home.right, 0f)),
    y = offset.y.coerceIn(minOf(-home.top, 0f), 0f),
)
