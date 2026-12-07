package com.meowl.was2up.common.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// 임시로 시스템 글꼴을 쓴다. SRS 6.3 글꼴이 정해지면 res/font에 넣고 AppFontFamily만 바꾼다.
private val AppFontFamily = FontFamily.Default

private fun style(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = AppFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
)

// 본문(body*)은 14sp 이상(NFR-11). Material 기본값의 bodySmall(12sp)을 14sp로 올렸다.
internal val AppTypography = Typography(
    headlineMedium = style(size = 26, lineHeight = 34, weight = FontWeight.Bold),
    headlineSmall = style(size = 22, lineHeight = 30, weight = FontWeight.Bold),
    titleLarge = style(size = 20, lineHeight = 28, weight = FontWeight.SemiBold),
    titleMedium = style(size = 17, lineHeight = 24, weight = FontWeight.SemiBold),
    titleSmall = style(size = 15, lineHeight = 22, weight = FontWeight.SemiBold),
    bodyLarge = style(size = 16, lineHeight = 24),
    bodyMedium = style(size = 15, lineHeight = 22),
    bodySmall = style(size = 14, lineHeight = 20),
    labelLarge = style(size = 15, lineHeight = 20, weight = FontWeight.SemiBold),
    labelMedium = style(size = 13, lineHeight = 18, weight = FontWeight.Medium),
    labelSmall = style(size = 12, lineHeight = 16, weight = FontWeight.Medium),
)
