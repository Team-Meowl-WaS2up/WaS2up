# recommendation

순수 Kotlin/JVM 모듈(NFR-07). Android 클래스에 의존하지 않고 에뮬레이터 없이 테스트한다.

```bash
cd android/recommendation && ./gradlew test
```

## 구성

| 패키지 | 내용 | 요구사항 |
| --- | --- | --- |
| `recommendation` | `Recommender`(추천 계산), `RecommendationConfig`(상수), 모델, `PlaceSearchClient`(외부 검색 인터페이스) | FR-R-02~04, SRS 5장 |
| `recommendation.kakao` | `KakaoLocalClient`(역 SW8, 식당 FD6, 주소·장소 검색), `HttpTransport` | FR-R-02, FR-R-04, FR-U-02, FR-A-08 |

## 사용

```kotlin
val client = KakaoLocalClient(restApiKey = BuildConfig.KAKAO_REST_API_KEY) // 키는 local.properties에서
val result = Recommender(client).recommend(
    RecommendationInput(
        startPoints = listOf(LatLng(37.5, 126.9), LatLng(37.5, 127.1)),
        keywords = KeywordWeight.fromParticipants(listOf(listOf("초밥"), listOf("초밥", "고기"))),
    ),
)
when (result) {
    is RecommendationResult.Success -> result.stations   // 상위 5개, result.foodInfoAvailable이 false면 "음식 정보 없음" 표시
    is RecommendationResult.NoCandidates -> /* 안내 메시지 */
}
// 호출 실패는 PlaceSearchException(KakaoApiException.kind로 네트워크/키/할당량 구분)
```

- 네트워크 호출은 내부에서 `Dispatchers.IO`로 실행한다. 호출하는 쪽은 아무 디스패처에서나 부르면 된다.
- 상수 조정은 `RecommendationConfig` 한 곳에서만 한다(SRS 5.3).
- 앱에 붙일 때는 `android/settings.gradle.kts`에 `include(":recommendation")`을 추가한다.
