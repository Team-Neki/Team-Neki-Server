-- 공유 대상을 media_id 에서 storage_key 로 바꾼다. TB_MEDIA 는 나중에 걷어내고 storage_key 만 쓰기로 해서 media_id 를 남기지 않는다.
-- V49 는 staging 에 이미 적용돼 있어 고치지 않고 이 마이그레이션으로 바꾼다.
-- 기존 행은 staging 테스트 데이터뿐이라 지운다. prod 는 V48, V49 와 함께 적용되어 빈 테이블이다.
DELETE FROM TB_SHARE_LINK;

DROP INDEX idx_share_link_user_media_expires;

ALTER TABLE TB_SHARE_LINK DROP COLUMN media_id;
ALTER TABLE TB_SHARE_LINK ADD COLUMN storage_key VARCHAR(255) NOT NULL;

-- 같은 사진 재공유 시 살아있는 토큰 재사용 조회용
CREATE INDEX idx_share_link_user_storage_key_expires
    ON TB_SHARE_LINK (user_id, storage_key, expires_at)
    WHERE deleted_at IS NULL;

-- 공유 발급·조회가 (owner_id, storage_key, status) 로 TB_MEDIA 를 찾는다. 공개 조회 경로라 매 요청 전체 스캔을 막는다.
-- TB_MEDIA 를 걷어낼 때 함께 사라진다.
CREATE INDEX idx_media_storage_key
    ON TB_MEDIA (storage_key);

COMMENT ON TABLE TB_SHARE_LINK IS '사진 공유 링크 (토큰 기반 공개 조회)';
COMMENT ON COLUMN TB_SHARE_LINK.user_id IS '공유한 사용자 ID (사진 소유자)';
COMMENT ON COLUMN TB_SHARE_LINK.storage_key IS '공유 대상 사진의 스토리지 키 (S3 키, 인생네컷 photo-booth/...)';
