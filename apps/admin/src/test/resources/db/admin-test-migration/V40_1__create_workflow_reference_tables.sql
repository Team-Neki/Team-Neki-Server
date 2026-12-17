-- Workflow가 운영에서 적재하는 읽기 전용 참조 테이블을 빈 테스트 DB에만 준비한다.
CREATE TABLE tb_photo_booth_enriched
(
    platform  VARCHAR(32) NOT NULL,
    idx       VARCHAR(64) NOT NULL,
    name      VARCHAR(255) NOT NULL,
    address   VARCHAR(255),
    location  geometry(Point, 4326),
    source_dt DATE NOT NULL,
    -- 운영은 기본값이 없다. 이 열을 모르는 PhotoBoothEnriched 로 넣는 테스트 행을 수집 지점으로 둔다
    source_type VARCHAR(16) NOT NULL DEFAULT 'COLLECTED',
    -- 운영은 NOT NULL 이다. 관리자 등록 지점은 TB_PHOTO_BOOTH_MANUAL.updated_at 이 실린다
    collected_at TIMESTAMP,
    b_code    CHAR(10),
    PRIMARY KEY (platform, idx)
);

CREATE TABLE tb_subway_station
(
    name      VARCHAR(60) NOT NULL,
    line_name VARCHAR(40) NOT NULL,
    location  geometry(Point, 4326) NOT NULL,
    PRIMARY KEY (name, line_name)
);

CREATE TABLE tb_legal_dong
(
    code      CHAR(10) PRIMARY KEY,
    level     SMALLINT NOT NULL,
    leaf_name VARCHAR(30) NOT NULL,
    full_name VARCHAR(60) NOT NULL
);
