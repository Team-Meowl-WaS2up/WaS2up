package com.meowl.was2up.common.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// 숲속 마을 테마 모서리(SRS 6.3). 버튼은 Material 기본값인 알약 모양을 그대로 쓴다.
internal val AppShapes = Shapes(
    // 입력 칸(OutlinedTextField)
    extraSmall = RoundedCornerShape(18.dp),
    // 키워드·상태 배지: 알약 모양
    small = RoundedCornerShape(percent = 50),
    // 카드
    medium = RoundedCornerShape(24.dp),
    // 바텀 시트
    large = RoundedCornerShape(28.dp),
    // 다이얼로그
    extraLarge = RoundedCornerShape(32.dp),
)
