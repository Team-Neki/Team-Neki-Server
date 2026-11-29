-- 공유 대상을 사진(photo_id)에서 media(media_id)로 바꾼다. 공유 기능은 media 도메인으로 옮겼다.
-- 사진을 지우면 media 가 DELETED 가 되므로, 조회 시 UPLOADED media 만 보면 사진 삭제도 410 으로 걸러진다.
-- V48 은 staging 에 이미 적용돼 있어 고치지 않고 이 마이그레이션으로 바꾼다.
-- 기존 행은 photo_id 를 media_id 로 옮길 수 없고 staging 테스트 데이터뿐이라 지운다. prod 는 V48 과 함께 적용되어 빈 테이블이다.
DELETE FROM TB_SHARE_LINK;

DROP INDEX idx_share_link_user_photo_expires;

ALTER TABLE TB_SHARE_LINK DROP COLUMN photo_id;
ALTER TABLE TB_SHARE_LINK ADD COLUMN media_id BIGINT NOT NULL;

-- 같은 media 재공유 시 살아있는 토큰 재사용 조회용
CREATE INDEX idx_share_link_user_media_expires
    ON TB_SHARE_LINK (user_id, media_id, expires_at)
    WHERE deleted_at IS NULL;

COMMENT ON TABLE TB_SHARE_LINK IS '사진(media) 공유 링크 (토큰 기반 공개 조회)';
COMMENT ON COLUMN TB_SHARE_LINK.user_id IS '공유한 사용자 ID (media 소유자)';
COMMENT ON COLUMN TB_SHARE_LINK.media_id IS '공유 대상 media ID (TB_MEDIA.id, 인생네컷 PHOTO_BOOTH)';
