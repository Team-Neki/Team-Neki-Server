-- BACKEND-332: 브랜드 소식 서빙(콜라보 API)에 필요한 제목·운영 기간과, 관리자가 고친 값을 담을 컬럼을 추가한다.
--
-- 제목·기간은 Workflow enrich 가 원문에서 추출해 쓴다. V56 은 제목을 "지어낸 값"이라 두지 않았지만, 서빙에 이름이
-- 필요해 enrich 가 정한 규칙(출처 제목, 없으면 본문의 의미 있는 첫 줄)으로 채우고 틀린 값은 관리자가 고친다.
-- 기간을 못 찾으면 NULL 이다.
--
-- admin_* 는 Admin 만 쓰고 Workflow 는 쓰지 않는다(admin_hidden 과 같음). 서빙은 관리자 값이 있으면 그 값을,
-- 없으면 enrich 값을 쓴다. 관리자 값을 NULL 로 되돌리면 다시 enrich 값이 나간다.
-- 상태(진행 중·예정·종료)와 신규 여부는 날짜와 오늘로 정해지는 값이라 저장하지 않고 API 가 응답할 때 계산한다.
--
-- enrich_version 은 없앤다. Workflow enrich 가 매 실행 완료 원문 전체를 다시 반영해 보강 규칙 버전으로
-- 재반영 대상을 고를 필요가 없다. 이 마이그레이션 뒤에는 enrich_version 을 쓰는 이전 Workflow 가 실패하므로
-- 이 버전을 적용한 다음 Workflow 를 배포한다.
ALTER TABLE TB_COLLABORATION
    ADD COLUMN title          VARCHAR(255) NULL,
    ADD COLUMN start_on       DATE         NULL,
    ADD COLUMN end_on         DATE         NULL,
    ADD COLUMN admin_title    VARCHAR(255) NULL,
    ADD COLUMN admin_excerpt  TEXT         NULL,
    ADD COLUMN admin_start_on DATE         NULL,
    ADD COLUMN admin_end_on   DATE         NULL,
    DROP COLUMN enrich_version;

COMMENT ON COLUMN TB_COLLABORATION.title IS '제목. 출처 제목, 없으면 본문의 의미 있는 첫 줄 (Workflow enrich)';
COMMENT ON COLUMN TB_COLLABORATION.start_on IS '운영 시작일 (KST). 원문에서 찾지 못하면 NULL (Workflow enrich)';
COMMENT ON COLUMN TB_COLLABORATION.end_on IS '운영 종료일 (KST). 원문에서 찾지 못하거나 종료일이 없으면 NULL (Workflow enrich)';
COMMENT ON COLUMN TB_COLLABORATION.admin_title IS '관리자가 고친 제목. 있으면 title 대신 노출. Admin 만 씀';
COMMENT ON COLUMN TB_COLLABORATION.admin_excerpt IS '관리자가 고친 본문. 있으면 excerpt 대신 노출. Admin 만 씀';
COMMENT ON COLUMN TB_COLLABORATION.admin_start_on IS '관리자가 고친 운영 시작일. 있으면 start_on 대신 사용. Admin 만 씀';
COMMENT ON COLUMN TB_COLLABORATION.admin_end_on IS '관리자가 고친 운영 종료일. 있으면 end_on 대신 사용. Admin 만 씀';
