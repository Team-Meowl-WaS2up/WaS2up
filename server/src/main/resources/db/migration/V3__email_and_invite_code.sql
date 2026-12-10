-- 친구 초대를 이메일로 한다: 이메일(카카오 계정)이 사용자를 가리키고, 닉네임은 겹쳐도 된다.
-- 초대 링크: 약속마다 추측하기 어려운 초대 코드를 둔다.

ALTER TABLE users DROP CONSTRAINT IF EXISTS users_nickname_key;
ALTER TABLE users ADD COLUMN email VARCHAR(255);
-- 대소문자 구분 없이 유일. 카카오가 이메일을 주지 않은 사용자는 null로 둔다.
CREATE UNIQUE INDEX uq_users_email_lower ON users (lower(email)) WHERE email IS NOT NULL;

ALTER TABLE appointments ADD COLUMN invite_code VARCHAR(32);
UPDATE appointments SET invite_code = substr(md5(random()::text || id::text || clock_timestamp()::text), 1, 16);
ALTER TABLE appointments ALTER COLUMN invite_code SET NOT NULL;
ALTER TABLE appointments ADD CONSTRAINT uq_appointments_invite_code UNIQUE (invite_code);
