-- 어드민 API 가 이미지를 mediaId 대신 storageKey 로 받으면서 서버가 storage_key 로 TB_MEDIA 를 찾는다 (BACKEND-300).
-- 지금은 인덱스가 없어 조회마다 전체 스캔이 되므로 unique index 를 건다. 키는 MediaKey 가 UUID 로 만들어 겹치지 않는다.
-- CONCURRENTLY 는 쓰지 않는다. Flyway 가 마이그레이션 동안 다른 연결에서 트랜잭션 lock 을 잡고 있어 CONCURRENTLY 가 그 트랜잭션이
-- 끝나기를 기다리며 멈춘다. 인덱스를 만드는 동안 TB_MEDIA 쓰기(업로드 티켓 발급·확정)가 잠깐 막힌다.
CREATE UNIQUE INDEX uk_media_storage_key ON TB_MEDIA (storage_key);
