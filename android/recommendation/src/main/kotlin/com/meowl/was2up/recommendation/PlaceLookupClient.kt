package com.meowl.was2up.recommendation

/** 지도에서 누른 가게의 ID와 위치로 이름·분류·주소·장소 링크를 찾는다. 카카오 Local API 구현은 kakao 패키지에 있다. */
interface PlaceLookupClient {
    /**
     * [near] 가까이(기본 [radiusM] 안)의 음식점과 카페 중 카카오 장소 ID가 [placeId]인 곳을 찾는다.
     * 지도 SDK가 가게 이름은 주지 않고 ID만 줘서, 위치 근처 검색 결과에서 ID가 같은 것을 고른다. 없으면 null이다.
     */
    suspend fun findPlace(placeId: String, near: LatLng, radiusM: Int = 100): Restaurant?
}
