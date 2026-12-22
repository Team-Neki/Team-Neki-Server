-- BACKEND-328: 분류 규칙이 정해지기 전에 수집한 브랜드 소식을 먼저 반영하려고 kind 를 NULL 허용으로 바꾼다.
-- NULL 은 아직 분류하지 않은 게시물이다. Workflow enrich 가 지금은 NULL 로 쓰고, 분류가 생기면 enrich_version 을 올려 다시 채운다.
-- V56 이 이미 staging 에 적용돼 V56 을 고치지 않고 새 버전으로 바꾼다.
ALTER TABLE TB_COLLABORATION ALTER COLUMN kind DROP NOT NULL;

COMMENT ON COLUMN TB_COLLABORATION.kind IS '분류 (COLLABORATION, FRAME, EVENT, NEWS). NULL 은 아직 분류하지 않음';
