-- 주선자가 추천 결과 중 하나를 약속 장소(역)로 확정한다. 확정 전에는 모두 NULL이다.
ALTER TABLE appointments
    ADD COLUMN confirmed_station_name VARCHAR(100),
    ADD COLUMN confirmed_station_lat  DOUBLE PRECISION,
    ADD COLUMN confirmed_station_lng  DOUBLE PRECISION;
