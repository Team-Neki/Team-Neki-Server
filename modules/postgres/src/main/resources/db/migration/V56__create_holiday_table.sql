-- 공휴일 알림(HOLIDAY_EXPLORE) 발송일 판정 원천. Team-Neki-Notification 의 holidays.csv(기동 시 인메모리 적재)를 대체한다.
-- Server batch 는 one-shot Job 이라 기동 이벤트 적재 대신 DB 를 매 실행 조회한다.
-- Notification 앱이 V3 에서 지운 holiday 테이블과 이름이 달라(tb_holiday) 겹치지 않는다.
--
-- 배포 순서: api/admin/batch 는 staging/prod 에서 Flyway validate 만 하고 마이그레이션을 적용하지 않는다.
--   Deploy Migration 으로 V56 이 먼저 적용돼야 새 파드가 뜬다(admin 은 Hibernate ddl-auto validate 도 한다).
--
-- 연간 갱신: 다음 해 공휴일은 INSERT 만 담은 새 마이그레이션 V<n>__add_<year>_holidays.sql 로 추가한다
--   (V19 선례, 별도 마이그레이션 PR -> Deploy Migration, 앱 재배포 불필요). 이 파일은 고치지 않는다.
--   - 날짜마다 한 행(연휴는 각 날짜를 개별 행). 대체공휴일도 원래 이름으로(예: 2026-08-17 = '광복절').
--   - notify_offset_days: 발송일 = holiday_date + offset. 0 = 당일, -1 = 전날. 허용 범위 -7 ~ 7(CHECK), ±2 초과는 조회 시 WARN.
--   - holiday_date 는 UNIQUE 다. 이미 있는 날짜를 고치려면 UPDATE 마이그레이션을 쓴다.

CREATE TABLE TB_HOLIDAY
(
    id                 BIGSERIAL PRIMARY KEY,
    holiday_date       DATE        NOT NULL,
    name               VARCHAR(64) NOT NULL,
    notify_offset_days INT         NOT NULL DEFAULT 0,
    created_at         TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_holiday_holiday_date UNIQUE (holiday_date),
    CONSTRAINT ck_holiday_notify_offset_days CHECK (notify_offset_days BETWEEN -7 AND 7)
);

COMMENT ON TABLE TB_HOLIDAY IS '공휴일 (공휴일 알림 발송일 판정 원천)';
COMMENT ON COLUMN TB_HOLIDAY.id IS '공휴일 고유 ID';
COMMENT ON COLUMN TB_HOLIDAY.holiday_date IS '공휴일 날짜 (날짜마다 한 행, 대체공휴일 포함)';
COMMENT ON COLUMN TB_HOLIDAY.name IS '알림 문구에 쓰는 공휴일명 (대체공휴일도 원래 이름)';
COMMENT ON COLUMN TB_HOLIDAY.notify_offset_days IS '발송일 = holiday_date + offset (0 당일, -1 전날, -7 ~ 7)';
COMMENT ON COLUMN TB_HOLIDAY.created_at IS '생성일시';
COMMENT ON COLUMN TB_HOLIDAY.updated_at IS '수정일시';

-- Team-Neki-Notification holidays.csv 18행 그대로
INSERT INTO TB_HOLIDAY (holiday_date, name, notify_offset_days)
VALUES
    -- 2026
    ('2026-07-17', '제헌절', 0),
    ('2026-08-15', '광복절', 0),
    -- 08-17: 광복절 대체공휴일 (정책상 기본명 '광복절')
    ('2026-08-17', '광복절', 0),
    ('2026-09-24', '추석', 0),
    ('2026-09-25', '추석', 0),
    ('2026-09-26', '추석', 0),
    ('2026-10-03', '개천절', 0),
    ('2026-10-05', '개천절', 0),
    ('2026-10-09', '한글날', 0),
    ('2026-12-25', '성탄절', 0),
    -- 2027
    ('2027-01-01', '신정', 0),
    ('2027-02-06', '설날', 0),
    ('2027-02-07', '설날', 0),
    ('2027-02-08', '설날', 0),
    ('2027-03-01', '삼일절', 0),
    ('2027-05-01', '노동절', 0),
    ('2027-05-05', '어린이날', 0),
    ('2027-05-13', '석가탄신일', 0);
