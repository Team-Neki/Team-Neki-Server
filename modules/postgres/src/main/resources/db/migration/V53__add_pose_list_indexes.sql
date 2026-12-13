-- BACKEND-309: 포즈 목록 조회가 정렬·필터 컬럼 인덱스 없이 매번 전체 스캔과 정렬을 한다.
-- 어드민 목록(GET /admin/pose)과 앱 목록·랜덤 포즈는 모두 @SQLRestriction(deleted_at IS NULL) 을 붙여
-- head_count 로 거르고 created_at DESC, id DESC 로 정렬한다. 살아있는 행에만 같은 순서로 인덱스를 건다.
-- 인원 필터가 있는 조회와 인원수별 count 는 첫 번째, 인원 필터가 없는 "전체" 조회는 두 번째 인덱스를 탄다.
-- relation 필터는 2인 포즈에만 있어 head_count 인덱스로 좁힌 뒤 거르면 충분하므로 따로 걸지 않는다.
-- CONCURRENTLY 는 쓰지 않는다(V51 과 같은 이유). 인덱스를 만드는 동안 TB_POSE 쓰기가 잠깐 막힌다.
CREATE INDEX idx_pose_head_count_created_at ON TB_POSE (head_count, created_at DESC, id DESC) WHERE deleted_at IS NULL;
CREATE INDEX idx_pose_created_at ON TB_POSE (created_at DESC, id DESC) WHERE deleted_at IS NULL;
