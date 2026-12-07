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
- 오류 응답은 항상 `{ "code": "...", "message": "..." }` 형태다.

### 3. 앱

```bash
cp android/local.properties.example android/local.properties   # 카카오 키 입력
```

에뮬레이터는 `http://10.0.2.2:8080`, 실제 폰은 같은 Wi-Fi의 PC IP를 서버 주소로 쓴다.

## 문서

- [개발 컨벤션](docs/conventions.md)
- [작업 분담과 PR 순서](docs/work-plan.md)

## 협업 규칙 (NFR-08)

- 초기 세팅 이후 `main`에 직접 푸시하지 않는다. 기능 브랜치 → PR → 리뷰 후 병합.
- 브랜치 이름: `feature/<영역>-<요구사항ID>` (예: `feature/server-FR-U-01`), 수정은 `fix/...`.
- 커밋/PR에 관련 요구사항 ID를 적는다.
- 키·비밀번호는 절대 커밋하지 않는다(NFR-04). 예시 파일(`*.example`)만 올린다.
