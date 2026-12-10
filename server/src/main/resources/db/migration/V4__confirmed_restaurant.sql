-- 주선자가 지도에서 직접 고른 약속 식당. 추천 결과에 없는 가게도 고를 수 있어 추천과 따로 저장한다.
ALTER TABLE appointments
    ADD COLUMN confirmed_restaurant_name     VARCHAR(100),
    ADD COLUMN confirmed_restaurant_category VARCHAR(100),
    ADD COLUMN confirmed_restaurant_address  VARCHAR(255),
    ADD COLUMN confirmed_restaurant_lat      DOUBLE PRECISION,
    ADD COLUMN confirmed_restaurant_lng      DOUBLE PRECISION,
    ADD COLUMN confirmed_restaurant_url      VARCHAR(300);
