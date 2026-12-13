-- 비즈 앱이 아니라 카카오 이메일을 받을 수 없어서 이메일 검색을 없애고, 닉네임 검색(부분 일치)으로 돌아간다.
-- 그래서 닉네임은 다시 유일해야 한다. 이미 겹치는 닉네임이 있으면 나중 사용자에게 번호를 붙여 구분한다.

DROP INDEX IF EXISTS uq_users_email_lower;
ALTER TABLE users DROP COLUMN IF EXISTS email;

UPDATE users u SET nickname = left(u.nickname, 45) || '_' || u.id
WHERE u.nickname IS NOT NULL
  AND EXISTS (SELECT 1 FROM users o WHERE o.nickname = u.nickname AND o.id < u.id);

ALTER TABLE users ADD CONSTRAINT users_nickname_key UNIQUE (nickname);
