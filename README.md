# WaS2up (Wassup)

출발지가 서로 다른 친구들에게 공평한 만남 장소(지하철역)와 주변 맛집을 추천하는 Android 약속 앱.
모바일앱개발 2026 Fall 팀 프로젝트 — 팀 Meowl (Eunsong, Seoyeong, Yeahsel).

요구사항 기준 문서: **WaS2up 요구사항 명세서 (SRS)**. 작업은 요구사항 ID(예: `FR-A-03`) 단위로 한다.

## 구조

```
android/   Android 앱 (Kotlin, Kakao Login/Maps SDK)
server/    Spring Boot 서버 (JWT, PostgreSQL)
docs/      문서
docker-compose.yml   로컬 PostgreSQL
```

## 사전 준비

- Android Studio (API 26+ 에뮬레이터 또는 실제 폰)
- JDK 17+
- Docker (PostgreSQL 실행용)
- 카카오 개발자 앱 등록: 네이티브 앱 키, REST API 키 발급

## 로컬 실행

### 1. DB

```bash
cp .env.example .env      # 값 채우기
docker compose up -d
```

### 2. 서버

Kotlin + Spring Boot, JDK 17. 서버는 `localhost:8080`에서 뜨고, DB 계정은 저장소 루트의 `.env`(또는 같은 이름의 환경 변수)에서 읽는다(`.env.example` 참고).

```bash
cd server
./gradlew bootRun       # Windows PowerShell: .\gradlew.bat bootRun
```

- 헬스 체크: `GET http://localhost:8080/api/v1/health` → `{"status":"UP"}` (DB가 꺼져 있으면 503 `DOWN`)
- 테스트: `./gradlew test` (Docker가 켜져 있어야 한다. PostgreSQL 컨테이너를 자동으로 띄운다)
- 오류 응답은 항상 `{ "code": "...", "message": "..." }` 형태다(로그인 필요 401, 권한 없음 403 포함).

#### 인증 (SRS 7.2)

1. 앱이 카카오 SDK로 받은 액세스 토큰을 보낸다: `POST /api/v1/auth/kakao` `{ "kakaoAccessToken": "..." }`
2. 서버가 카카오에 토큰을 확인하고 서버 JWT를 돌려준다: `{ "accessToken": "<JWT>", "isNewUser": true }`
   - `isNewUser`는 프로필(닉네임)이 아직 없으면 `true`다. 앱은 `true`면 프로필 입력 화면으로 보낸다.
3. 이후 모든 요청에 `Authorization: Bearer <JWT>` 헤더를 넣는다. JWT는 21일 뒤 만료되고, 만료되면 1번부터 다시 한다.
4. 내 프로필: `GET`·`PUT /api/v1/users/me` (`nickname` 1~20자, `homeAddress`, `homeLat`, `homeLng`). 닉네임이 중복이면 409 `NICKNAME_ALREADY_EXISTS`.
5. 회원 탈퇴: `DELETE /api/v1/users/me` → 204. 내가 주선한 약속은 통째로, 다른 약속에서는 내 참여 정보만 삭제된다. 탈퇴한 사용자의 토큰은 이후 모든 API에서 401이고, 같은 카카오 계정으로 다시 로그인하면 신규 가입이다.

#### 약속 (SRS 7.3)

- `POST /api/v1/appointments` `{ "title": "...", "startsAt": "2026-12-20T09:30:00Z" }` → 201, 상세 응답. 만든 사람이 주선자이자 첫 참여자다. 지난 시각이나 빈 제목은 400.
- `GET /api/v1/appointments?filter=upcoming|past` (생략하면 `upcoming`): 내가 참여한 약속 카드 목록.
  `id, title, startsAt, status, keywords(합집합), invitedCount, hostNickname`. upcoming은 가까운 순, past는 최근 순.
- `GET /api/v1/appointments/{id}`: 상세. 참여자만 볼 수 있다(아니면 403, 없으면 404 `APPOINTMENT_NOT_FOUND`).
  `participants[]`(`userId, nickname, isHost, start{label,address,lat,lng}|null, keywords[]`)와 `recommendations[]`(순위 순, 추천 전에는 빈 배열)를 포함한다.
- `PATCH /api/v1/appointments/{id}` `{ "title"?, "startsAt"? }`: 보낸 항목만 수정, 상세 응답. **주선자만**(아니면 403). 둘 다 없거나 지난 시각이면 400.
- `POST /api/v1/appointments/{id}/cancel`: 취소, 상세 응답. **주선자만**. 데이터는 지우지 않고 `status`만 `CANCELED`가 된다.
- `DELETE /api/v1/appointments/{id}` → 204. **주선자만**, 취소됐거나 시작 시각이 지난 약속만 삭제할 수 있다(진행 예정이면 409 `APPOINTMENT_NOT_DELETABLE`). 참여자·키워드·추천도 함께 사라진다.
- 이미 취소된 약속을 수정하거나 다시 취소하면 409 `APPOINTMENT_CANCELED`.
- `GET /api/v1/users?nickname=`: 초대할 사용자 검색. 닉네임 부분 일치(대소문자 무시), 최대 20건, 본인 제외. `[{ "id", "nickname" }]`.
- `POST /api/v1/appointments/{id}/participants` `{ "userId": 12 }` → 201, 상세 응답. **주선자만.** 수락 없이 바로 참여자가 된다.
  이미 참여 중이면 409 `ALREADY_PARTICIPANT`, 없는 사용자는 404 `USER_NOT_FOUND`, 취소된 약속은 409 `APPOINTMENT_CANCELED`.
- `DELETE /api/v1/appointments/{id}/participants/{userId}` → 204. 주선자는 누구든 내보낼 수 있고, 참여자는 본인만 나갈 수 있다(남을 내보내면 403).
  **주선자는 나갈 수 없다**(409 `HOST_CANNOT_LEAVE`, 약속을 취소해야 한다). 나가면 그 사람의 출발지와 키워드도 사라진다.
- `PUT /api/v1/appointments/{id}/participants/me` `{ "startLabel"?, "startAddress"?, "startLat"?, "startLng"?, "keywords": [...] }` → 200, 상세 응답. **본인 것만** 통째로 교체한다.
  `keywords`는 필수(빈 배열이면 모두 삭제), 앞뒤 공백·빈 값·중복은 서버가 정리하고 최대 5개·각 50자(넘으면 400). 출발지를 비우려면 `startLat`, `startLng`를 null로(또는 생략) 보내면 앱이 집 좌표를 쓴다. 좌표는 둘 다 보내거나 둘 다 생략해야 하고, 이름·주소는 좌표가 있을 때만 보낼 수 있다(아니면 400).
  취소된 약속은 409 `APPOINTMENT_CANCELED`, 참여자가 아니면 403. 이미 지난 약속은 허용한다. 저장된 추천은 건드리지 않으니, 바꾼 뒤 다시 추천받으면 앱이 `PUT .../recommendations`로 덮어쓴다.
- `PUT /api/v1/appointments/{id}/recommendations` `{ "items": [ { rank, stationName, stationLat, stationLng, maxDistanceM, gapM, matchedCount, score, restaurants[{name, category}] } ] }`: 앱이 계산한 추천 결과를 저장하고 상세 응답을 돌려준다. **참여자 누구나** 저장할 수 있고, 기존 결과는 모두 덮어쓴다.
  항목은 1~5개, `rank`는 1부터 겹치지 않게 이어져야 하고, `score`는 0~1, 식당은 역당 최대 30개다. 빈 목록은 400, 취소된 약속은 409 `APPOINTMENT_CANCELED`. 서버는 값을 다시 계산하지 않고 저장만 한다.
- `status`는 서버가 계산한다: `UPCOMING`(취소 안 됨, 시작 전), `PAST`(취소 안 됨, 시작 시각이 지남), `CANCELED`(취소됨, past 목록에 나온다).
- 시각은 모두 UTC ISO-8601이고, 표시 시 앱이 `Asia/Seoul`로 바꾼다.

`JWT_SECRET`(32자 이상)은 `.env`에 넣는다. 비어 있거나 짧으면 서버가 시작되지 않는다.

### 3. 앱

```bash
cp android/local.properties.example android/local.properties   # 카카오 키 입력
```

에뮬레이터는 `http://10.0.2.2:8080`, 실제 폰은 같은 Wi-Fi의 PC IP를 서버 주소로 쓴다.

Android Studio에서 `android/` 폴더를 열고 `app`을 실행한다. 명령줄 빌드:

```bash
cd android && ./gradlew :app:assembleDebug
```

compileSdk 37.1이 필요하다(없으면 첫 빌드 때 SDK Manager가 받는다). JDK는 Android Studio 내장 JDK(17 이상)면 된다.
`SDK location not found`가 나오면 `ANDROID_HOME`(또는 `local.properties`의 `sdk.dir`)을 설정한다. 명령줄에서 `jlink` 오류가 나면(GraalVM 등) `JAVA_HOME`을 Android Studio 내장 JDK(`.../Android Studio.app/Contents/jbr/Contents/Home`)로 지정한다.
`KAKAO_NATIVE_APP_KEY`는 카카오 로그인, `KAKAO_REST_API_KEY`는 역·식당 검색에 쓴다. 단위 테스트: `cd android && ./gradlew :app:testDebugUnitTest`.

## 문서

- [개발 컨벤션](docs/conventions.md)
- [작업 분담과 PR 순서](docs/work-plan.md)

## 협업 규칙 (NFR-08)

- 초기 세팅 이후 `main`에 직접 푸시하지 않는다. 기능 브랜치 → PR → 리뷰 후 병합.
- 브랜치 이름: `feature/<영역>-<요구사항ID>` (예: `feature/server-FR-U-01`), 수정은 `fix/...`.
- 커밋/PR에 관련 요구사항 ID를 적는다.
- 키·비밀번호는 절대 커밋하지 않는다(NFR-04). 예시 파일(`*.example`)만 올린다.
