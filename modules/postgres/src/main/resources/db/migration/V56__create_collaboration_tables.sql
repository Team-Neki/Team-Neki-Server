-- BACKEND-324: 브랜드 소식(콜라보) 게시물과 이미지. Workflow enrich 가 쓰고 API 는 읽기만 한다.
-- 설계: 브랜드 소식 파이프라인 HLD, 브랜드 소식 DB 반영 LLD (Sprint 위키)
--
-- 게시물은 출처 게시물 하나에 한 행이다. Workflow 는 (brand_id, source_type, external_id) 로 upsert 해서
-- 재반영해도 id 와 관리자 컬럼(admin_*)이 바뀌지 않는다. brand_id 는 Workflow 의 Platform 값을 TB_BRAND.platform(V32)
-- 으로 찾아 넣는다. 브랜드는 다른 아그리게이트라 V27 원칙대로 FK 없이 ID 로만 참조한다.
--
-- 지금 두지 않는 컬럼과 이유
--   * 제목: Instagram 원문에 제목이 없다. 캡션 첫 줄로 지어낸 값을 저장하지 않는다
--   * 운영 시작일·종료일: 기간 추출을 보류했다(HLD 2.4). 재개하면 컬럼을 추가하고 Workflow 가 다시 채운다
--   * 관리자 대표 이미지: 관리자 기능이 정해질 때까지 보류. 그 전까지 가장 작은 image_order 를 대표로 쓴다
CREATE TABLE TB_COLLABORATION
(
    id                 BIGSERIAL    PRIMARY KEY,
    brand_id           BIGINT       NOT NULL,
    source_type        VARCHAR(20)  NOT NULL,
    external_id        VARCHAR(64)  NOT NULL,
    source_url         VARCHAR(500) NOT NULL,
    excerpt            TEXT         NULL,
    kind               VARCHAR(20)  NOT NULL,
    published_on       DATE         NULL,
    first_observed_at  TIMESTAMP    NOT NULL,
    source_observed_at TIMESTAMP    NOT NULL,
    enrich_version     INT          NOT NULL,
    admin_hidden       BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at         TIMESTAMP    NOT NULL,
    updated_at         TIMESTAMP    NOT NULL
);

-- Workflow upsert 의 충돌 키. 선두가 brand_id 라 브랜드 필터 조회도 이 인덱스를 탄다.
-- 한 브랜드가 같은 유형의 출처를 둘 이상 가지면(e.g. 웹 게시판 두 곳) 출처 구분 컬럼을 이 키에 추가해야 한다.
CREATE UNIQUE INDEX uk_collaboration_source ON TB_COLLABORATION (brand_id, source_type, external_id);

COMMENT ON TABLE TB_COLLABORATION IS '브랜드 소식(콜라보) 게시물. Workflow enrich 가 반영';
COMMENT ON COLUMN TB_COLLABORATION.id IS '콜라보 ID';
COMMENT ON COLUMN TB_COLLABORATION.brand_id IS '브랜드 ID (TB_BRAND.id, FK 없음)';
COMMENT ON COLUMN TB_COLLABORATION.source_type IS '출처 유형 (WEB, INSTAGRAM)';
COMMENT ON COLUMN TB_COLLABORATION.external_id IS '출처 게시물 ID (Instagram shortcode, 웹 게시판 글 번호)';
COMMENT ON COLUMN TB_COLLABORATION.source_url IS '원문 링크';
COMMENT ON COLUMN TB_COLLABORATION.excerpt IS '표시용 본문 (Instagram 캡션, 웹 게시판 본문 텍스트)';
COMMENT ON COLUMN TB_COLLABORATION.kind IS '분류 (COLLABORATION, FRAME, EVENT, NEWS)';
COMMENT ON COLUMN TB_COLLABORATION.published_on IS '원문 게시일 (KST, 확인하지 못하면 NULL)';
COMMENT ON COLUMN TB_COLLABORATION.first_observed_at IS '처음 수집한 관측 시각 (KST)';
COMMENT ON COLUMN TB_COLLABORATION.source_observed_at IS '현재 반영본의 관측 시각 (KST). 더 오래된 관측이 덮지 않는 기준';
COMMENT ON COLUMN TB_COLLABORATION.enrich_version IS '반영본을 만든 Workflow 보강 규칙 버전';
COMMENT ON COLUMN TB_COLLABORATION.admin_hidden IS '관리자 숨김 여부. Admin 만 쓰고 Workflow 는 바꾸지 않음';
COMMENT ON COLUMN TB_COLLABORATION.created_at IS '최초 반영 일시 (KST)';
COMMENT ON COLUMN TB_COLLABORATION.updated_at IS '마지막 반영 일시 (KST)';

-- 게시물 이미지. 원문 순서대로 0 부터 빈 번호 없이 매긴다(동영상은 빼고 다시 번호를 매김).
-- Workflow 는 재반영할 때 게시물의 이미지 행을 지우고 다시 넣으므로, 이미지 행에는 관리자 값을 두지 않는다.
-- 게시물에 종속되므로 같은 아그리게이트 안의 FK 로 강제하고 게시물 삭제 시 함께 정리한다(V27 원칙).
CREATE TABLE TB_COLLABORATION_IMAGE
(
    collaboration_id BIGINT       NOT NULL,
    image_order      INT          NOT NULL,
    storage_key      VARCHAR(255) NOT NULL,
    width            INT          NULL,
    height           INT          NULL,
    PRIMARY KEY (collaboration_id, image_order),
    CONSTRAINT fk_collaboration_image_collaboration
        FOREIGN KEY (collaboration_id) REFERENCES TB_COLLABORATION (id) ON DELETE CASCADE
);

COMMENT ON TABLE TB_COLLABORATION_IMAGE IS '브랜드 소식(콜라보) 게시물 이미지. Workflow enrich 가 반영';
COMMENT ON COLUMN TB_COLLABORATION_IMAGE.collaboration_id IS '콜라보 ID';
COMMENT ON COLUMN TB_COLLABORATION_IMAGE.image_order IS '원문 순서 (0 부터, 가장 작은 값이 대표 이미지)';
COMMENT ON COLUMN TB_COLLABORATION_IMAGE.storage_key IS '서비스 미디어 버킷의 WebP 변환본 키. 출처 이미지 URL 은 저장하지 않음';
COMMENT ON COLUMN TB_COLLABORATION_IMAGE.width IS '픽셀 너비';
COMMENT ON COLUMN TB_COLLABORATION_IMAGE.height IS '픽셀 높이';
