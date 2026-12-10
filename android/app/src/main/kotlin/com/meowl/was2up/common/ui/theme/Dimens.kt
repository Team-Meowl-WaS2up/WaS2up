package com.meowl.was2up.common.ui.theme

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 화면 간격과 크기. 화면 코드에서 숫자 dp 대신 이 값을 쓴다. */
object Dimens {
    val SpacingXs = 4.dp
    val SpacingSm = 8.dp
    val SpacingMd = 16.dp
    val SpacingLg = 24.dp
    val SpacingXl = 32.dp

    val LogoSize = 96.dp

    /** 카카오 로그인 버튼 높이(카카오 디자인 가이드 권장 크기). */
    val KakaoButtonHeight = 52.dp

    /** 카카오 로그인 버튼 모서리(카카오 디자인 가이드). 앱 테마의 카드 모서리와 따로 둔다. */
    val KakaoButtonRadius = 12.dp

    /** 카드 아래 단색 그림자가 내려오는 거리(StickerCard). */
    val StickerShadowOffset = 4.dp

    val ProgressSizeSmall = 20.dp
    val ProgressStrokeSmall = 2.dp

    /** 화면 좌우 여백. */
    val ScreenPadding = 20.dp

    /** 닉네임 첫 글자 동그라미(초대·참여자 목록). */
    val AvatarSize = 40.dp

    /** 추천 지도의 역 표시(SCR-07). */
    val MapPinSize = 22.dp
    val MapPinSelectedSize = 32.dp
    val MapPinRing = 3.dp
    val MapStartPinSize = 18.dp
    val MapMeetingPinSize = 40.dp
    val MapRestaurantPinSize = 14.dp
    val MapRestaurantPinSelectedSize = 24.dp
    val MapLabelText = 14.sp
    val MapLabelTextStroke = 2.dp

    /** 지도와 순위 목록 사이 손잡이. */
    val SplitHandleHeight = 28.dp
    val SplitHandleWidth = 48.dp
    val SplitHandleThickness = 5.dp

    /** 순위 숫자 동그라미. */
    val RankBadgeSize = 36.dp

    /** 최소 터치 영역(NFR-11). */
    val MinTouchTarget = 48.dp

    val StateIconSize = 48.dp

    val BorderWidth = 1.dp

    /** 목록 맨 아래 항목이 플로팅 버튼에 가리지 않게 두는 아래 여백. */
    val FabClearance = 96.dp
}
