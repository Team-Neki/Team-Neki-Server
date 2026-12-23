-- BACKEND-332: 브랜드 소식 서빙(콜라보 API)에 필요한 제목·운영 기간과, 관리자가 고친 값을 담을 컬럼을 추가한다.
--
-- 제목·기간은 Workflow enrich 가 원문에서 추출해 쓴다. V56 은 제목을 "지어낸 값"이라 두지 않았지만, 서빙에 이름이
-- 필요해 enrich 가 정한 규칙(출처 제목, 없으면 본문의 의미 있는 첫 줄)으로 채우고 틀린 값은 관리자가 고친다.
-- 기간을 못 찾으면 NULL 이다.
--
-- admin_* 는 Admin 만 쓰고 Workflow 는 쓰지 않는다(admin_hidden 과 같음). 서빙은 관리자 값이 있으면 그 값을,
-- 없으면 enrich 값을 쓴다. 관리자 값을 NULL 로 되돌리면 다시 enrich 값이 나간다.
-- 기간은 "종료일 없음(상시)"도 관리자가 정할 수 있어야 해서 NULL 만으로는 덮어쓰기 여부를 알 수 없다.
-- admin_period_override 가 TRUE 면 admin_start_on, admin_end_on 을 NULL 까지 그대로 쓴다.
-- 상태(진행 중·예정·종료)와 신규 여부는 날짜와 오늘로 정해지는 값이라 저장하지 않고 API 가 응답할 때 계산한다.
--
-- enrich_version 은 Workflow enrich 가 매 실행 전체를 다시 반영하기로 해 더 쓰지 않는다. 여기서는 NOT NULL 만 풀어
-- 값을 쓰는 이전 Workflow 와 쓰지 않는 새 Workflow 가 모두 돈다. Workflow 롤백 여지가 없어지면 다음 버전에서 지운다.
ALTER TABLE TB_COLLABORATION
    ADD COLUMN title                 VARCHAR(255) NULL,
    ADD COLUMN start_on              DATE         NULL,
    ADD COLUMN end_on                DATE         NULL,
    ADD COLUMN admin_title           VARCHAR(255) NULL,
    ADD COLUMN admin_excerpt         TEXT         NULL,
    ADD COLUMN admin_period_override BOOLEAN      NOT NULL DEFAULT FALSE,
    ADD COLUMN admin_start_on        DATE         NULL,
    ADD COLUMN admin_end_on          DATE         NULL,
    ALTER COLUMN enrich_version DROP NOT NULL;

COMMENT ON COLUMN TB_COLLABORATION.title IS '제목. 출처 제목, 없으면 본문의 의미 있는 첫 줄 (Workflow enrich)';
COMMENT ON COLUMN TB_COLLABORATION.start_on IS '운영 시작일 (KST). 원문에서 찾지 못하면 NULL (Workflow enrich)';
COMMENT ON COLUMN TB_COLLABORATION.end_on IS '운영 종료일 (KST). 원문에서 찾지 못하거나 종료일이 없으면 NULL (Workflow enrich)';
COMMENT ON COLUMN TB_COLLABORATION.admin_title IS '관리자가 고친 제목. 있으면 title 대신 노출. Admin 만 씀';
COMMENT ON COLUMN TB_COLLABORATION.admin_excerpt IS '관리자가 고친 본문. 있으면 excerpt 대신 노출. Admin 만 씀';
COMMENT ON COLUMN TB_COLLABORATION.admin_period_override IS '관리자 기간 사용 여부. TRUE 면 start_on, end_on 대신 admin_start_on, admin_end_on 을 NULL 까지 그대로 씀. Admin 만 씀';
COMMENT ON COLUMN TB_COLLABORATION.admin_start_on IS '관리자가 정한 운영 시작일. admin_period_override 가 TRUE 일 때만 사용. Admin 만 씀';
COMMENT ON COLUMN TB_COLLABORATION.admin_end_on IS '관리자가 정한 운영 종료일. admin_period_override 가 TRUE 일 때만 사용하며 NULL 은 종료일 없음. Admin 만 씀';
COMMENT ON COLUMN TB_COLLABORATION.enrich_version IS '더 쓰지 않음(BACKEND-332). 이전 Workflow 만 씀. 다음 버전에서 삭제';
