-- 기존 members 테이블에만 남아 있는 자체 로그인 컬럼을 제거하는 MySQL 스크립트입니다.
-- kakao_accounts는 이미 삭제된 현재 DB 상태를 대상으로 합니다.
-- 앱을 중지하고 백업한 뒤 한 번만 실행하세요.

ALTER TABLE members
    MODIFY COLUMN email VARCHAR(254) NULL;

ALTER TABLE members
    DROP INDEX uk_members_login_id,
    DROP COLUMN login_id,
    DROP COLUMN password_hash;
