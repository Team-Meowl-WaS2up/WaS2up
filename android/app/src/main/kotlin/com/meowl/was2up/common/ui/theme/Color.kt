package com.meowl.was2up.common.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// 숲속 마을 테마(SRS 6.3): 크림색 종이 바탕에 나뭇잎·하늘색을 얹고, 노을빛 감 주황을 포인트로 조금만 쓴다.
// 화면 코드는 색 코드를 직접 쓰지 않고 MaterialTheme.colorScheme을 쓴다.
// 글자와 배경의 대비는 4.5:1 이상으로 골랐다(NFR-11).

private val Leaf = Color(0xFF3D7A45)
private val LeafDeep = Color(0xFF1F4A26)
private val LeafNight = Color(0xFF2A5A31)
private val Sprout = Color(0xFFDDEFCB)
private val SproutNight = Color(0xFF9FD3A0)
private val SproutInk = Color(0xFF10381A)

private val Sky = Color(0xFF2F6F98)
private val SkyDeep = Color(0xFF1D4A66)
private val SkyNight = Color(0xFF1E4F70)
private val ClearSky = Color(0xFFD6ECF7)
private val ClearSkyNight = Color(0xFF9CCBEA)
private val SkyInk = Color(0xFF0E3550)

// 감 주황: 새 약속 버튼, 고른 추천 역처럼 '지금 볼 곳' 하나에만 쓴다.
private val Persimmon = Color(0xFFF2894A)
private val PersimmonSoft = Color(0xFFFDE3CF)
private val PersimmonDeep = Color(0xFF7A3510)
private val PersimmonInk = Color(0xFF3B1A06)
private val PersimmonNight = Color(0xFFFFB68A)
private val PersimmonNightInk = Color(0xFF4E2100)
private val PersimmonNightDeep = Color(0xFF6E3412)
private val PersimmonNightSoft = Color(0xFFFFDCC6)

private val Berry = Color(0xFFB3402F)
private val BerrySoft = Color(0xFFF6DCD6)
private val BerryDeep = Color(0xFF8A2E21)
private val BerryNight = Color(0xFFFFB4A8)
private val BerryInk = Color(0xFF690F05)

private val Paper = Color(0xFFFBF6E6)
private val PaperCard = Color(0xFFFFFDF6)
private val PaperShade = Color(0xFFF4EEDF)
private val PaperDeep = Color(0xFFEFE6D2)
private val Bark = Color(0xFFE3D5B8)
private val Wood = Color(0xFF4A3826)
private val WoodSoft = Color(0xFF7A6650)
private val WoodLine = Color(0xFF8C7759)

private val NightGround = Color(0xFF1E1A14)
private val NightCard = Color(0xFF2A241B)
private val NightRaised = Color(0xFF342D22)
private val NightShade = Color(0xFF3A3226)
private val NightBark = Color(0xFF14110C)
private val NightOutline = Color(0xFFA08C6E)

internal val LightColors = lightColorScheme(
    primary = Leaf,
    onPrimary = Color.White,
    primaryContainer = Sprout,
    onPrimaryContainer = LeafDeep,
    secondary = Sky,
    onSecondary = Color.White,
    secondaryContainer = ClearSky,
    onSecondaryContainer = SkyDeep,
    tertiary = Persimmon,
    onTertiary = PersimmonInk,
    tertiaryContainer = PersimmonSoft,
    onTertiaryContainer = PersimmonDeep,
    error = Berry,
    onError = Color.White,
    errorContainer = BerrySoft,
    onErrorContainer = BerryDeep,
    background = Paper,
    onBackground = Wood,
    surface = Paper,
    onSurface = Wood,
    surfaceVariant = PaperDeep,
    onSurfaceVariant = WoodSoft,
    surfaceContainerLowest = PaperCard,
    surfaceContainerLow = PaperCard,
    surfaceContainer = PaperShade,
    surfaceContainerHigh = PaperShade,
    surfaceContainerHighest = PaperDeep,
    outline = WoodLine,
    // 카드 아래 단색 그림자와 구분선에 쓴다.
    outlineVariant = Bark,
)

internal val DarkColors = darkColorScheme(
    primary = SproutNight,
    onPrimary = SproutInk,
    primaryContainer = LeafNight,
    onPrimaryContainer = Sprout,
    secondary = ClearSkyNight,
    onSecondary = SkyInk,
    secondaryContainer = SkyNight,
    onSecondaryContainer = ClearSky,
    tertiary = PersimmonNight,
    onTertiary = PersimmonNightInk,
    tertiaryContainer = PersimmonNightDeep,
    onTertiaryContainer = PersimmonNightSoft,
    error = BerryNight,
    onError = BerryInk,
    errorContainer = BerryDeep,
    onErrorContainer = BerrySoft,
    background = NightGround,
    onBackground = PaperDeep,
    surface = NightGround,
    onSurface = PaperDeep,
    surfaceVariant = NightShade,
    onSurfaceVariant = Bark,
    surfaceContainerLowest = NightCard,
    surfaceContainerLow = NightCard,
    surfaceContainer = NightRaised,
    surfaceContainerHigh = NightRaised,
    surfaceContainerHighest = NightShade,
    outline = NightOutline,
    outlineVariant = NightBark,
)

// 카카오 로그인 버튼 색. 카카오 디자인 가이드가 정한 값이라 앱 테마와 관계없이 고정한다(다크 모드 포함).
val KakaoContainer = Color(0xFFFEE500)
val KakaoContent = Color(0xD9000000)

// 숲 배경(SkyTime) 위에 바로 그리는 색. 하늘 그림에 맞춘 값이라 앱 테마와 관계없이 고정한다.
val ForestTitle = LeafDeep
val ForestNightTitle = Color(0xFFFFF6D8)
val ForestDayGradient = listOf(Color(0xFFBCE4FA), Color(0xFFE2F3F5), Paper, Paper)
val ForestSunsetGradient = listOf(Color(0xFFF8B58A), Color(0xFFFDDDBE), Color(0xFFFBF3E0), Color(0xFFFBF3E0))
val ForestNightGradient = listOf(Color(0xFF18224E), Color(0xFF2B3A70), Color(0xFF4A5B90), Color(0xFF4A5B90))

// 친구 고르는 창의 파스텔 바탕과 글자색. 바탕이 항상 밝아서 다크 모드에서도 글자색을 고정한다.
val FriendCardPeach = PersimmonSoft
val FriendCardSky = ClearSky
val FriendCardSprout = Sprout
val FriendCardBerry = BerrySoft
val FriendCardSand = PaperDeep
val FriendCardInk = Wood

// 메인 화면 장면(home_scene_*) 맨 윗줄의 하늘색. 긴 화면에서 그림 위쪽 빈 곳을 잇는다.
val HomeSkyTopDay = Color(0xFFDCEFF6)
val HomeSkyTopSunset = Color(0xFFF3BD9F)
val HomeSkyTopNight = Color(0xFF25356F)

// 장면 위에 코드로 그리는 풀·꽃·나뭇잎·반딧불.
val GrassDark = Color(0xFF4C7A18)
val GrassMid = Color(0xFF77A422)
val GrassLight = Color(0xFFA8C93A)
val PetalWhite = Color(0xFFFFF6E2)
val PetalPink = Color(0xFFFF8DA6)
val PetalYellow = Color(0xFFFFD23A)
val FlowerCenter = Color(0xFFF2A614)
val FireflyGlow = Color(0xFFFFF3A0)

// 밤에 캐릭터를 장면에 맞춰 살짝 어둡게 곱하는 색.
val MascotNightTint = Color(0xFFD7D9EC)

// 뛰는 캐릭터 밑의 그림자.
val FriendShadow = Color(0x47283814)
