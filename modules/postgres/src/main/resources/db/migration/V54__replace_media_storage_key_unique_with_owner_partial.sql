-- 공유받은 사진 저장(B 방안): 같은 storage_key 를 가리키는 TB_MEDIA 행을 받은 사람 소유로 하나 더 만든다.
-- 그래서 V51 의 storage_key 전체 unique 를 없애고, 소유자별 UPLOADED 행만 unique 로 건다.
--  - 같은 사람이 같은 사진을 두 번 저장하는 것을 막는다. 지운 뒤(DELETED) 다시 저장하는 것은 허용한다.
--  - 앱의 사전 검사·위반 후 재조회(getActiveMediaByStorageKey)도 같은 범위(status = 'UPLOADED')를 본다.
--  - storage_key 가 겹치는 경우는 공유 저장뿐이고(일반 업로드는 매번 새 UUID key), 사본은 항상 UPLOADED 로 INSERT 한다.
--  - storage_key 단독 조회(admin getMediaIds, 공유 링크 재검증)는 바인드 파라미터 generic plan 에서 partial index 를
--    못 탈 수 있어 일반 인덱스 idx_media_storage_key 를 따로 둔다. V52 주석의 "V51 uk 를 탄다" 는 이 인덱스로 대체된다.
-- 주의: S3 객체를 물리 삭제할 때는 지우려는 행을 제외하고 같은 storage_key 를 쓰는 status <> 'DELETED' 행이 하나도 없을 때만 지워야 한다.
-- 기존 데이터는 V51 로 storage_key 가 전체 unique 였으므로 새 unique 생성이 실패하지 않는다.
-- 되돌리기 주의: 이 마이그레이션 이후 공유 저장 행이 생기면 V51 의 전체 unique 를 다시 만들 수 없다.
-- CONCURRENTLY 는 쓰지 않는다 (V51 주석과 같은 이유). 인덱스를 만드는 동안 TB_MEDIA 쓰기가 잠깐 막힌다.
DROP INDEX uk_media_storage_key;
CREATE INDEX idx_media_storage_key ON TB_MEDIA (storage_key);
CREATE UNIQUE INDEX uk_media_storage_key_owner_uploaded ON TB_MEDIA (storage_key, owner_id) WHERE status = 'UPLOADED';
COMMENT ON COLUMN TB_PHOTO_IMAGE.upload_method IS '사진 업로드 방식 (QR, DIRECT_UPLOAD, SHARE)';
