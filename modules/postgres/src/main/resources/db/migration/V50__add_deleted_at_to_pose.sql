-- BACKEND-295: 어드민 포즈 삭제를 soft delete 로 한다.
-- 삭제된 포즈는 엔티티의 @SQLRestriction 으로 앱 목록·상세·랜덤·스크랩 목록과 어드민 목록에서 빠진다.
-- TB_SCRAP_POSE 의 FK 는 ON DELETE CASCADE 지만 행을 지우지 않으므로 사용자 스크랩 행은 남는다.
ALTER TABLE TB_POSE ADD COLUMN deleted_at TIMESTAMP NULL;

-- 삭제된 포즈가 source_key 를 영구 점유하지 않도록 살아있는 행에만 UNIQUE 를 건다 (V46 의 uk_pose_source_key 교체).
-- 애플리케이션의 사전 중복 검사(findExistingSourceKeys)도 @SQLRestriction 으로 살아있는 행만 보므로 범위가 같다.
ALTER TABLE TB_POSE DROP CONSTRAINT uk_pose_source_key;
CREATE UNIQUE INDEX uk_pose_source_key ON TB_POSE (source_key) WHERE deleted_at IS NULL;

COMMENT ON COLUMN TB_POSE.deleted_at IS '삭제일시 (soft delete). NULL 인 행만 조회된다';
