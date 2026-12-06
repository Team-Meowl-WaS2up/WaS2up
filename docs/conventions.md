# 개발 컨벤션

기준 문서는 SRS(요구사항 명세서)다. 이 문서와 SRS가 충돌하면 SRS를 먼저 고치고 팀에 알린다.

## 1. Git / 브랜치

- `main`은 항상 빌드되는 상태로 둔다. 직접 푸시하지 않고 PR로만 합친다(NFR-08).
- 브랜치 이름: `<타입>/<영역>-<요약 또는 요구사항ID>`
  - 타입: `feature`, `fix`, `docs`, `chore`, `refactor`, `test`
  - 영역: `android`, `server`, `rec`(추천 모듈), `docs`
  - 예: `feature/server-FR-U-01`, `fix/android-home-filter`
- 브랜치는 `main`에서 따고, 병합 전에 `main`을 rebase 또는 merge해 충돌을 먼저 푼다.
- 커밋 메시지: Conventional Commits. `<type>(<scope>): <한 줄 요약>`
  - 예: `feat(server): 카카오 토큰 검증과 JWT 발급 (FR-U-01)`
  - type은 `feat`, `fix`, `docs`, `chore`, `refactor`, `test`, `style` 중에서 쓴다.
- 커밋은 의미 단위로 쪼갠다. 한 PR에 서로 다른 요구사항을 섞지 않는다.

## 2. Pull Request

- 크기: 변경 약 400줄 이하, 하나의 요구사항 묶음만 다룬다. 크면 쪼갠다.
- 제목은 커밋 형식을 따르고, 본문은 PR 템플릿을 채운다(관련 요구사항 ID, 확인 방법, 체크리스트).
- 리뷰: 최소 1명 승인 후 병합한다. 작성자가 아닌 사람이 병합 버튼을 누른다.
- 병합 방식은 Squash and merge로 통일하고 병합 후 브랜치를 지운다.
- 리뷰 요청 후 24시간 안에 첫 응답을 목표로 한다. 데모 직전에는 가능한 빨리 본다.
- 성능 요구가 있는 PR(NFR-02)은 측정 시간을 PR 설명에 적는다.
- 서로 의존하는 PR은 설명 첫 줄에 `Depends on #번호`를 적는다.

## 3. 공통 규칙

- 코드 식별자와 커밋 scope는 영어, 주석·PR·문서는 한국어를 쓴다.
- 키·비밀번호·토큰은 커밋하지 않는다(NFR-04). 앱은 `local.properties`, 서버는 환경 변수로 읽고 `*.example`만 올린다.
- 좌표는 `lat`, `lng` 실수로 통일한다. 카카오 API의 `x`(경도), `y`(위도) 변환은 한 곳에서만 한다.
- 시간은 서버가 UTC ISO-8601로 주고받고, 앱이 `Asia/Seoul`로 표시한다.
- 사용하지 않는 코드, 주석 처리한 코드, 디버그 출력은 병합 전에 지운다.
- TODO에는 담당자와 요구사항 ID를 쓴다: `// TODO(eunsong): FR-R-08`.

## 4. Kotlin 공통

- Kotlin 공식 코딩 컨벤션을 따르고, 포맷은 ktlint(Android Studio 기본 포맷터 설정 포함)로 맞춘다.
- 이름: 클래스 `PascalCase`, 함수·변수 `camelCase`, 상수 `UPPER_SNAKE_CASE`, 패키지 소문자.
- `!!`는 쓰지 않는다. null은 `?.`, `?:`, 명시적 검사로 다룬다.
- 기본은 `val`, 불변 `data class`를 쓴다. 매직 넘버는 이름 있는 상수나 설정 객체로 뺀다.
- 한 파일에는 관련된 클래스만 둔다. 한 함수는 한 가지 일을 하고, 길어지면 쪼갠다.
- 루트 패키지는 `com.meowl.was2up`이다.

## 5. Android (`android/`)

- 구조: 기능별 패키지(`auth`, `appointment`, `recommendation`, `settings`, `common`) 안에 `ui`, `data`, `domain`을 둔다.
- 패턴: MVVM, UI는 Jetpack Compose(Material 3)로 통일한다. 상태는 `ViewModel`의 `StateFlow`로 노출한다.
- DI: Hilt. 화면 ViewModel은 `@HiltViewModel`로 만들고 화면에서 `hiltViewModel()`로 받는다.
- 내비게이션: Navigation Compose의 타입 안전 경로(`navigation/Routes.kt`)를 쓴다. 새 화면은 경로를 추가하고 `Was2upNavHost`에 등록한다.
- 비동기: Kotlin Coroutines. 네트워크와 디스크 작업은 `Dispatchers.IO`로 하고 메인 스레드에서 하지 않는다(NFR-03).
- 네트워크: Retrofit과 kotlinx.serialization으로 통일한다. 토큰 첨부는 인터셉터 한 곳에서 한다.
- 화면 문구는 모두 `strings.xml`에 둔다. 한국어가 기본이다(NFR-10).
- 색·글꼴·모서리는 SRS 6.3 테마 값을 `common/ui/theme`(`Color.kt`, `Type.kt`, `Shape.kt`)에 정의하고 `MaterialTheme`으로 쓴다. 간격·크기는 `Dimens`를 쓴다. 화면 코드에 색 코드나 숫자 dp를 직접 쓰지 않는다. Compose 밖(창 배경, 런처 아이콘)에서 쓰는 색만 `colors.xml`에 둔다.
- 터치 영역 48dp 이상, 본문 14sp 이상을 지킨다(NFR-11).
- 모든 화면은 로딩, 빈 목록, 오류(재시도 버튼) 상태를 가진다(6.4, NFR-06). `common/ui/UiState`와 `StateContent`를 쓴다.
- 추천 모듈(`android/recommendation`)은 순수 Kotlin/JVM 모듈이다. Android 클래스를 import하지 않고, 카카오 호출은 인터페이스 뒤에 둔다(NFR-07).
- 추천 상수는 `RecommendationConfig` 한 곳에서만 정의한다(5.3).
- 리소스 이름: 레이아웃 `screen_home`, `item_appointment_card`, 문자열 `home_title`처럼 `영역_용도`로 짓는다.

## 6. 서버 (`server/`)

- Spring Boot, Gradle, PostgreSQL. 패키지는 도메인별로 `user`, `appointment`, `recommendation`, `auth`, `common`을 두고 각각 `controller`, `service`, `repository`, `dto`, `entity`로 나눈다.
- 컨트롤러는 요청 검증과 응답 변환만 하고, 규칙은 서비스에 둔다. 엔티티를 API로 직접 반환하지 않고 DTO를 쓴다.
- 스키마는 마이그레이션 파일(Flyway)로 관리하고, 스키마 변경 PR에는 SRS 7장 수정도 포함한다.
- API는 `/api/v1`, JSON, 필드는 `camelCase`, 경로는 복수형 명사를 쓴다(7.3).
- 오류 응답은 `{ "code": "APPOINTMENT_NOT_FOUND", "message": "..." }` 형태다. 상태 코드는 400/401/403/404/409만 쓴다(7.4).
- 권한 검사는 서비스에서 한다: 주선자 전용 동작, 참여자만 약속 조회(NFR-05). 권한 테스트를 함께 쓴다.
- 비밀 값은 환경 변수로만 읽고 `application.yml`에는 기본 이름만 둔다.
- 서버 실행 포트는 8080이다.

## 7. 테스트

- 추천 모듈: SRS 5.4의 4개 시나리오를 JVM 단위 테스트로 작성한다(필수).
- 서버: 서비스와 권한 규칙은 단위 테스트, API는 통합 테스트로 최소 정상·권한 오류 케이스를 쓴다.
- 앱: ViewModel 로직은 단위 테스트, 화면은 데모 시나리오 수동 확인으로 대신한다.
- 테스트 이름은 동작을 설명한다: `중심점이_좌우대칭이면_중간역이_1위다`.
- PR 병합 전에 변경한 영역의 빌드와 테스트가 통과해야 한다.

## 8. 팀 결정이 필요한 항목

| 항목 | 제안 |
| --- | --- |
| 서버 언어 | Kotlin(앱과 같은 언어, 모델 공유 없음에도 문법 통일) 또는 Java. SRS 10장 2번을 따라 확정 |

위 항목은 PR에서 확정하고 이 표를 지운 뒤 해당 절에 반영한다.
