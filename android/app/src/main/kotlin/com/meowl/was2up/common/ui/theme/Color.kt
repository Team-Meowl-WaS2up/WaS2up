package com.meowl.was2up.common.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// 임시 팔레트. SRS 6.3 값이 확정되면 이 파일과 res/values/colors.xml만 바꾼다.
// 화면 코드는 색 코드를 직접 쓰지 않고 MaterialTheme.colorScheme을 쓴다.

private val Indigo600 = Color(0xFF4F46E5)
private val Indigo100 = Color(0xFFE0E7FF)
private val Indigo900 = Color(0xFF1E1B4B)
private val Indigo300 = Color(0xFFA5B4FC)
private val Indigo800 = Color(0xFF3730A3)

private val Coral600 = Color(0xFFC2410C)
private val Coral100 = Color(0xFFFFEDD5)
private val Coral900 = Color(0xFF431407)
private val Coral300 = Color(0xFFFDBA74)
private val Coral800 = Color(0xFF9A3412)

private val Red600 = Color(0xFFBA1A1A)
private val Red100 = Color(0xFFFFDAD6)
private val Red900 = Color(0xFF410002)
private val Red300 = Color(0xFFFFB4AB)
private val Red800 = Color(0xFF93000A)

private val Neutral10 = Color(0xFF1B1B1F)
private val Neutral20 = Color(0xFF303034)
private val Neutral90 = Color(0xFFE4E1E6)
private val Neutral99 = Color(0xFFFFFBFF)
private val NeutralVariant30 = Color(0xFF46464F)
private val NeutralVariant50 = Color(0xFF777680)
private val NeutralVariant80 = Color(0xFFC7C5D0)
private val NeutralVariant90 = Color(0xFFE4E1EC)

internal val LightColors = lightColorScheme(
    primary = Indigo600,
    onPrimary = Color.White,
    primaryContainer = Indigo100,
    onPrimaryContainer = Indigo900,
    secondary = Coral600,
    onSecondary = Color.White,
    secondaryContainer = Coral100,
    onSecondaryContainer = Coral900,
    error = Red600,
    onError = Color.White,
    errorContainer = Red100,
    onErrorContainer = Red900,
    background = Neutral99,
    onBackground = Neutral10,
    surface = Neutral99,
    onSurface = Neutral10,
    surfaceVariant = NeutralVariant90,
    onSurfaceVariant = NeutralVariant30,
    outline = NeutralVariant50,
)

internal val DarkColors = darkColorScheme(
    primary = Indigo300,
    onPrimary = Indigo900,
    primaryContainer = Indigo800,
    onPrimaryContainer = Indigo100,
    secondary = Coral300,
    onSecondary = Coral900,
    secondaryContainer = Coral800,
    onSecondaryContainer = Coral100,
    error = Red300,
    onError = Red900,
    errorContainer = Red800,
    onErrorContainer = Red100,
    background = Neutral10,
    onBackground = Neutral90,
    surface = Neutral10,
    onSurface = Neutral90,
    surfaceVariant = NeutralVariant30,
    onSurfaceVariant = NeutralVariant80,
    outline = NeutralVariant50,
)

// 카카오 로그인 버튼 색. 카카오 디자인 가이드가 정한 값이라 앱 테마와 관계없이 고정한다(다크 모드 포함).
val KakaoContainer = Color(0xFFFEE500)
val KakaoContent = Color(0xD9000000)
