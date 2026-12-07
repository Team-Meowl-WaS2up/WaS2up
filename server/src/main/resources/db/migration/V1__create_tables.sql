-- SRS 7.1 테이블 5개. 컬럼을 바꿀 때는 새 V번호 파일을 추가하고 SRS 7장도 함께 고친다.
-- 부모가 삭제되면 자식도 함께 지운다(회원 탈퇴 시 참여 기록, 주선자 탈퇴 시 약속 삭제: SRS 10장 8번).

CREATE TABLE users (
    id           BIGSERIAL PRIMARY KEY,
    kakao_id     BIGINT           NOT NULL UNIQUE,
    -- 최초 로그인 직후(프로필 입력 전)에는 비어 있다. 값이 있으면 중복 불가(초대 검색에 쓰임).
    nickname     VARCHAR(50) UNIQUE,
    home_address VARCHAR(255),
    home_lat     DOUBLE PRECISION,
    home_lng     DOUBLE PRECISION,
    created_at   TIMESTAMPTZ      NOT NULL DEFAULT now()
);

CREATE TABLE appointments (
    id         BIGSERIAL PRIMARY KEY,
    host_id    BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    title      VARCHAR(100) NOT NULL,
    starts_at  TIMESTAMPTZ  NOT NULL,
    -- 지난 약속(past)은 저장하지 않는다. starts_at이 현재보다 이전이고 ACTIVE인 약속으로 계산한다.
    status     VARCHAR(20)  NOT NULL CHECK (status IN ('ACTIVE', 'CANCELED')),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_appointments_host_id ON appointments (host_id);

CREATE TABLE participants (
    id             BIGSERIAL PRIMARY KEY,
    appointment_id BIGINT NOT NULL REFERENCES appointments (id) ON DELETE CASCADE,
    user_id        BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    -- 출발지는 약속별로 입력한다. 비어 있으면 앱이 users의 집 좌표를 쓴다.
    start_label    VARCHAR(100),
    start_address  VARCHAR(255),
    start_lat      DOUBLE PRECISION,
    start_lng      DOUBLE PRECISION,
    CONSTRAINT uq_participants_appointment_user UNIQUE (appointment_id, user_id)
);
CREATE INDEX idx_participants_user_id ON participants (user_id);

CREATE TABLE participant_keywords (
    id             BIGSERIAL PRIMARY KEY,
    participant_id BIGINT      NOT NULL REFERENCES participants (id) ON DELETE CASCADE,
    keyword        VARCHAR(50) NOT NULL,
    CONSTRAINT uq_participant_keywords_participant_keyword UNIQUE (participant_id, keyword)
);

CREATE TABLE recommendations (
    id             BIGSERIAL PRIMARY KEY,
    appointment_id BIGINT           NOT NULL REFERENCES appointments (id) ON DELETE CASCADE,
    rank           INTEGER          NOT NULL,
    station_name   VARCHAR(100)     NOT NULL,
    station_lat    DOUBLE PRECISION NOT NULL,
    station_lng    DOUBLE PRECISION NOT NULL,
    max_distance_m DOUBLE PRECISION NOT NULL,
    gap_m          DOUBLE PRECISION NOT NULL,
    matched_count  INTEGER          NOT NULL,
    score          DOUBLE PRECISION NOT NULL,
    restaurants    JSONB            NOT NULL DEFAULT '[]'::jsonb,
    computed_at    TIMESTAMPTZ      NOT NULL DEFAULT now(),
    -- 약속당 최신 결과만 유지한다(저장 시 기존 행을 지우고 다시 넣음).
    CONSTRAINT uq_recommendations_appointment_rank UNIQUE (appointment_id, rank)
);
