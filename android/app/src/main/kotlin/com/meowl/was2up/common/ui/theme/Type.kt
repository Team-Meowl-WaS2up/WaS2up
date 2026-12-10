package com.meowl.was2up.common.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.meowl.was2up.R

// 숲속 마을 테마 글꼴(SRS 6.3). 둘 다 SIL Open Font License 1.1이고, 라이선스는 assets/licenses에 함께 넣었다.
// 제목·버튼: Jua(둥글고 통통한 손글씨). 굵기가 하나뿐이라 Normal로 쓴다.
private val DisplayFontFamily = FontFamily(Font(R.font.jua_regular))

// 본문: Gowun Dodum. 굵게(Bold)는 시스템이 합성한다.
private val BodyFontFamily = FontFamily(Font(R.font.gowun_dodum_regular))

private fun display(size: Int, lineHeight: Int) = TextStyle(
    fontFamily = DisplayFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
)

private fun body(size: Int, lineHeight: Int) = TextStyle(
    fontFamily = BodyFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
)

// 본문(body*)은 14sp 이상(NFR-11). Material 기본값의 bodySmall(12sp)을 14sp로 올렸다.
internal val AppTypography = Typography(
    headlineMedium = display(size = 28, lineHeight = 36),
    headlineSmall = display(size = 24, lineHeight = 32),
    titleLarge = display(size = 22, lineHeight = 30),
    titleMedium = display(size = 19, lineHeight = 26),
    titleSmall = display(size = 17, lineHeight = 24),
    bodyLarge = body(size = 16, lineHeight = 25),
    bodyMedium = body(size = 15, lineHeight = 23),
    bodySmall = body(size = 14, lineHeight = 21),
    labelLarge = display(size = 17, lineHeight = 22),
    labelMedium = body(size = 14, lineHeight = 19),
    labelSmall = body(size = 12, lineHeight = 16),
)
