-- BACKEND-312: 관리자가 관리하는 검색 사전과 기능 공통 버전 발행(S3 업로드·롤백·정합 맞추기) 테이블.
-- 사전은 카테고리 -> 키워드 -> 변형어(동의어·오타·축약어) 구조다. 키워드와 변형어를 한 테이블에 두고,
-- 카테고리 안에서는 키워드와 변형어를 통틀어 앞뒤 공백만 지운 글자 그대로 UNIQUE 다 (대소문자·안쪽 공백은 구분).
-- 발행 테이블은 feature 로 기능을 나눈다 (지금은 DICTIONARY 뿐). 활성 버전은 S3 매니페스트가 아니라 TB_PUBLICATION 이 가리키고
-- S3 에는 버전 본문만 {s3_prefix}/versions/{version}/dictionary.json 으로 둔다. 본문을 읽는 검색 서버·Workflow 연동은 다음 단계다.
CREATE TABLE TB_DICTIONARY_CATEGORY
(
    id         BIGSERIAL PRIMARY KEY,
    name       VARCHAR(50) NOT NULL,
    created_at TIMESTAMP   NOT NULL,
    updated_at TIMESTAMP   NOT NULL,

    CONSTRAINT uk_dictionary_category_name UNIQUE (name)
);

COMMENT ON TABLE TB_DICTIONARY_CATEGORY IS '검색 사전 카테고리. 키워드가 있으면 삭제할 수 없음';
COMMENT ON COLUMN TB_DICTIONARY_CATEGORY.id IS '카테고리 ID. 발행 본문의 categories[].id';
COMMENT ON COLUMN TB_DICTIONARY_CATEGORY.name IS '카테고리 이름 (예: 브랜드). 앞뒤 공백만 지운 값';
COMMENT ON COLUMN TB_DICTIONARY_CATEGORY.created_at IS '생성일시';
COMMENT ON COLUMN TB_DICTIONARY_CATEGORY.updated_at IS '수정일시';

INSERT INTO TB_DICTIONARY_CATEGORY (name, created_at, updated_at)
VALUES ('브랜드', now(), now()),
       ('지점명', now(), now()),
       ('지하철', now(), now());

CREATE TABLE TB_DICTIONARY_TERM
(
    id          BIGSERIAL PRIMARY KEY,
    category_id BIGINT       NOT NULL,
    keyword_id  BIGINT,
    term        VARCHAR(100) NOT NULL,
    term_type   VARCHAR(20)  NOT NULL,
    version     BIGINT       NOT NULL DEFAULT 0,
    created_at  TIMESTAMP    NOT NULL,
    updated_at  TIMESTAMP    NOT NULL,

    CONSTRAINT fk_dictionary_term_category FOREIGN KEY (category_id) REFERENCES TB_DICTIONARY_CATEGORY (id),
    CONSTRAINT fk_dictionary_term_keyword FOREIGN KEY (keyword_id) REFERENCES TB_DICTIONARY_TERM (id) ON DELETE CASCADE,
    CONSTRAINT ck_dictionary_term_type CHECK (term_type IN ('KEYWORD', 'SYNONYM', 'TYPO', 'ABBREVIATION')),
    CONSTRAINT ck_dictionary_term_keyword_link CHECK ((term_type = 'KEYWORD') = (keyword_id IS NULL)),
    CONSTRAINT uk_dictionary_term_category_term UNIQUE (category_id, term)
);

CREATE INDEX idx_dictionary_term_keyword_id ON TB_DICTIONARY_TERM (keyword_id);

COMMENT ON TABLE TB_DICTIONARY_TERM IS '검색 사전 용어. 키워드와 그 변형어. 카테고리 안에서 term 은 UNIQUE';
COMMENT ON COLUMN TB_DICTIONARY_TERM.id IS '용어 ID';
COMMENT ON COLUMN TB_DICTIONARY_TERM.category_id IS '카테고리 ID';
COMMENT ON COLUMN TB_DICTIONARY_TERM.keyword_id IS '변형어가 속한 키워드 행 ID. 키워드 행이면 NULL. 키워드를 지우면 함께 지워짐';
COMMENT ON COLUMN TB_DICTIONARY_TERM.term IS '용어. 앞뒤 공백만 지운 입력 그대로 (대소문자·안쪽 공백 유지)';
COMMENT ON COLUMN TB_DICTIONARY_TERM.term_type IS '용어 종류 (KEYWORD 키워드, SYNONYM 동의어, TYPO 오타, ABBREVIATION 축약어)';
COMMENT ON COLUMN TB_DICTIONARY_TERM.version IS '낙관적 락 버전. 키워드 수정·삭제가 동시에 일어나면 나중 요청이 실패함';
COMMENT ON COLUMN TB_DICTIONARY_TERM.created_at IS '생성일시';
COMMENT ON COLUMN TB_DICTIONARY_TERM.updated_at IS '수정일시. 키워드 행은 변형어만 바뀌어도 갱신';

CREATE TABLE TB_PUBLICATION_VERSION
(
    id         BIGSERIAL PRIMARY KEY,
    feature    VARCHAR(30)  NOT NULL,
    version    INT          NOT NULL,
    content    TEXT         NOT NULL,
    checksum   VARCHAR(64)  NOT NULL,
    size_bytes BIGINT       NOT NULL,
    note       VARCHAR(255),
    created_by BIGINT,
    s3_key     VARCHAR(300),
    created_at TIMESTAMP    NOT NULL,
    updated_at TIMESTAMP    NOT NULL,

    CONSTRAINT uk_publication_version_feature_version UNIQUE (feature, version)
);

COMMENT ON TABLE TB_PUBLICATION_VERSION IS '발행 버전. 만든 시점의 본문 전체를 담는 불변 스냅샷';
COMMENT ON COLUMN TB_PUBLICATION_VERSION.id IS '버전 행 ID';
COMMENT ON COLUMN TB_PUBLICATION_VERSION.feature IS '기능 (DICTIONARY)';
COMMENT ON COLUMN TB_PUBLICATION_VERSION.version IS '기능별 버전 번호. 1부터 1씩 증가';
COMMENT ON COLUMN TB_PUBLICATION_VERSION.content IS '발행 본문 (JSON)';
COMMENT ON COLUMN TB_PUBLICATION_VERSION.checksum IS '본문 UTF-8 바이트의 sha256 hex. S3 객체 메타데이터 sha256 과 비교';
COMMENT ON COLUMN TB_PUBLICATION_VERSION.size_bytes IS '본문 UTF-8 바이트 수';
COMMENT ON COLUMN TB_PUBLICATION_VERSION.note IS '관리자 메모';
COMMENT ON COLUMN TB_PUBLICATION_VERSION.created_by IS '만든 관리자 ID (TB_USERS.id)';
COMMENT ON COLUMN TB_PUBLICATION_VERSION.s3_key IS '마지막으로 업로드에 성공한 S3 키. 올린 적 없으면 NULL';
COMMENT ON COLUMN TB_PUBLICATION_VERSION.created_at IS '생성일시';
COMMENT ON COLUMN TB_PUBLICATION_VERSION.updated_at IS '수정일시 (s3_key 갱신)';

CREATE TABLE TB_PUBLICATION
(
    feature                   VARCHAR(30) PRIMARY KEY,
    s3_prefix                 VARCHAR(200) NOT NULL,
    schedule_enabled          BOOLEAN      NOT NULL,
    schedule_interval_minutes INT          NOT NULL,
    active_version_id         BIGINT,
    last_scheduled_at         TIMESTAMP,
    created_at                TIMESTAMP    NOT NULL,
    updated_at                TIMESTAMP    NOT NULL,

    CONSTRAINT fk_publication_active_version FOREIGN KEY (active_version_id) REFERENCES TB_PUBLICATION_VERSION (id)
);

COMMENT ON TABLE TB_PUBLICATION IS '기능별 발행 설정과 활성 버전. 활성 버전의 단일 기준';
COMMENT ON COLUMN TB_PUBLICATION.feature IS '기능 (DICTIONARY)';
COMMENT ON COLUMN TB_PUBLICATION.s3_prefix IS 'S3 키 prefix. 끝 슬래시 없음. 바꾸면 다음 수동 발행이나 스케줄 실행부터 새 prefix 에 씀';
COMMENT ON COLUMN TB_PUBLICATION.schedule_enabled IS '스케줄러가 활성 버전을 S3 와 맞출지 여부';
COMMENT ON COLUMN TB_PUBLICATION.schedule_interval_minutes IS '스케줄 확인 주기(분). 1~1440';
COMMENT ON COLUMN TB_PUBLICATION.active_version_id IS '활성 버전 ID. 업로드에 성공한 수동 발행만 바꿈';
COMMENT ON COLUMN TB_PUBLICATION.last_scheduled_at IS '스케줄러가 마지막으로 확인한 시각 (분 단위)';
COMMENT ON COLUMN TB_PUBLICATION.created_at IS '생성일시';
COMMENT ON COLUMN TB_PUBLICATION.updated_at IS '수정일시';

INSERT INTO TB_PUBLICATION (feature, s3_prefix, schedule_enabled, schedule_interval_minutes, created_at, updated_at)
VALUES ('DICTIONARY', 'search/dictionary', false, 60, now(), now());

CREATE TABLE TB_PUBLICATION_HISTORY
(
    id         BIGSERIAL PRIMARY KEY,
    feature    VARCHAR(30)  NOT NULL,
    version_id BIGINT       NOT NULL,
    action     VARCHAR(20)  NOT NULL,
    result     VARCHAR(20)  NOT NULL,
    message    VARCHAR(500),
    actor_id   BIGINT,
    s3_key     VARCHAR(300) NOT NULL,
    created_at TIMESTAMP    NOT NULL,

    CONSTRAINT fk_publication_history_version FOREIGN KEY (version_id) REFERENCES TB_PUBLICATION_VERSION (id),
    CONSTRAINT ck_publication_history_action CHECK (action IN ('PUBLISH', 'ROLLBACK', 'SCHEDULED')),
    CONSTRAINT ck_publication_history_result CHECK (result IN ('SUCCESS', 'FAILURE'))
);

CREATE INDEX idx_publication_history_feature_created_at ON TB_PUBLICATION_HISTORY (feature, created_at DESC);

COMMENT ON TABLE TB_PUBLICATION_HISTORY IS '발행 업로드 이력. 성공·실패 모두 남김';
COMMENT ON COLUMN TB_PUBLICATION_HISTORY.id IS '이력 ID';
COMMENT ON COLUMN TB_PUBLICATION_HISTORY.feature IS '기능 (DICTIONARY)';
COMMENT ON COLUMN TB_PUBLICATION_HISTORY.version_id IS '올린 버전 ID';
COMMENT ON COLUMN TB_PUBLICATION_HISTORY.action IS 'PUBLISH 수동 발행, ROLLBACK 활성보다 낮은 버전 수동 발행, SCHEDULED 스케줄러 재업로드';
COMMENT ON COLUMN TB_PUBLICATION_HISTORY.result IS 'SUCCESS 또는 FAILURE';
COMMENT ON COLUMN TB_PUBLICATION_HISTORY.message IS '실패 사유';
COMMENT ON COLUMN TB_PUBLICATION_HISTORY.actor_id IS '수동 발행한 관리자 ID (TB_USERS.id). 스케줄러면 NULL';
COMMENT ON COLUMN TB_PUBLICATION_HISTORY.s3_key IS '업로드한(시도한) S3 키';
COMMENT ON COLUMN TB_PUBLICATION_HISTORY.created_at IS '생성일시';
