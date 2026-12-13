# 오라클 : 공유받은 사진 저장 (POST /api/photos/shared)

공유 링크(웹/딥링크)로 받은 사진을 받은 사람 앨범에 저장합니다. 요청은 `{ "token": String, "folderId": Long? }` 이고 응답은 data 없는 `BaseResponse()` 입니다. S3 에 다시 올리지 않고, 원본과 같은 `storage_key` 를 가리키는 받은 사람 소유 `TB_MEDIA` 행(UPLOADED, admin_managed=false)과 `TB_PHOTO_IMAGE` 행(upload_method=SHARE)을 새로 만듭니다.

V54 는 `TB_MEDIA` 의 storage_key 전체 unique(V51)를 지우고 `(storage_key, owner_id) WHERE status = 'UPLOADED'` partial unique 와 storage_key 일반 인덱스를 만듭니다. 앱의 사전 조회·위반 후 재조회(`getActiveMediaByStorageKey`)도 UPLOADED 를 보므로 두 범위가 같습니다.

이 문서는 공유 저장 작업의 완료 판정 기준을 다룹니다. auto 는 명령이 판정하고, manual 은 배포 후 사람이 확인합니다. 명령은 저장소 루트에서 그대로 실행합니다. 이 브랜치(`feat/photo-share-save`)는 `feat/photo-share-link` 위에 쌓인 stacked 브랜치라 diff 기준은 `origin/feat/photo-share-link` 입니다.

## O-0. 공통

| id | 종류 | 판정 | 명령/절차 |
|---|---|---|---|
| O-0-1 | auto | 포맷 검사 통과 | `./gradlew spotlessCheck -q` 종료코드 0 |
| O-0-2 | auto | 테스트 전부 통과 | `./gradlew test -q` 종료코드 0 |
| O-0-3 | auto | 코드 산출물에 이모지 없음 | `git diff origin/feat/photo-share-link...HEAD -- '*.kt' \| perl -CSD -ne '$c++ if /^\+.*[\x{1F300}-\x{1FAFF}\x{2600}-\x{27BF}]/; END { print $c+0 }'` = 0 |

## O-A. 엔드포인트·스키마

| id | 종류 | 판정 |
|---|---|---|
| O-A-1 | auto | 저장 E2E 통과 (새 저장, 폴더 지정, 두 번 저장 멱등, 받은 사람에게 같은 key 의 INITIATED 행이 있어도 새 UPLOADED 사본 생성, 공유자 본인 저장 no-op, 받은 사람 삭제 후 재저장, 공유자 삭제 후에도 받은 사진 유지, 받은 사람 삭제 후에도 공유자 링크 유지, 받은 사람의 재공유, 동시 저장, 400 D-01/D-04, 404 D-19, 410 D-20, 403 D-996). 동시 저장 케이스는 `ShareService.copyForReceiver` 를 트랜잭션 안에서 호출하면 깨지는 회귀를 확률적으로 탐지한다(확정 검증은 ShareServiceTest 의 위반 후 재조회 케이스) : `./gradlew :apps:api:test --tests 'com.neki.api.e2e.media.share.*' -q` 종료코드 0 |
| O-A-2 | auto | V54 partial unique 통과 (UPLOADED+UPLOADED 위반, UPLOADED+INITIATED 허용, DELETED 섞이면 허용, owner 다르면 허용) : `./gradlew :apps:api:test --tests 'com.neki.api.e2e.media.MediaStorageKeyIndexTest' -q` 종료코드 0 |
| O-A-3 | auto | ArchUnit 통과 : `./gradlew :apps:api:test --tests 'com.neki.api.rule.ArchitectureRulesTest' -q` 종료코드 0 |
| O-A-4 | auto | 단위 테스트 통과 (ShareServiceTest, MediaServiceTest, CopySharedMediaUseCaseTest, SaveSharedPhotoUseCaseTest, PhotoImageRequestValidationTest) : `./gradlew :domain:test --tests 'com.neki.domain.media.*' -q` 와 `./gradlew :apps:api:test --tests 'com.neki.api.photo.*' --tests 'com.neki.api.media.*Share*' --tests 'com.neki.api.media.application.usecase.CopySharedMediaUseCaseTest' -q` 종료코드 0 |
| O-A-5 | auto | 마이그레이션은 V54 하나만 추가 : `git diff --name-only origin/feat/photo-share-link...HEAD -- modules/postgres` 가 V54 하나 |
| O-A-6 | auto | 기존 V51, V52 미수정 (Flyway checksum) : `git diff --name-only origin/feat/photo-share-link...HEAD -- 'modules/postgres/src/main/resources/db/migration/V5[12]*'` 가 비어 있음 |
| O-A-7 | auto | admin 테스트 통과 (같은 key 의 비 관리자 PHOTO_BOOTH 행이 있어도 포즈 등록은 관리자 행으로 성공, 관리자 표시 없는 기존 로고 유지) : `./gradlew :apps:admin:test -q` 종료코드 0 |

## O-R. 릴리스

| id | 종류 | 판정 |
|---|---|---|
| O-R-1 | manual | main 머지 후에만 staging 에 배포했고 V53 -> V54 순서로 적용됐다 (`out-of-order: false` 라 V54 가 먼저 적용되면 V53 이 validate 실패). 이후 admin, batch 가 정상 기동 |
| O-R-2 | manual | staging 에서 받은 사람이 공유 링크로 저장하면 앨범에 나온다. 공유자가 원본을 삭제한 뒤에도 받은 사진은 남는다 |
| O-R-3 | manual | PR 본문에 고지했다: Notification WEEKLY_REMINDER 등이 `tb_photo_image.created_at` 기준이라 받은 사진 저장도 업로드로 집계된다 / V54 이후 공유 저장 행이 생기면 V51 의 전체 unique 로 롤백할 수 없다 |

## 기존 photo-share.md O-A-5 와의 관계

`docs/oracle/photo-share.md` 의 O-A-5(`origin/main...HEAD` 기준 마이그레이션이 V52 하나)는 PR #378(`feat/photo-share-link`) 기준 판정이라 고치지 않는다. 이 브랜치의 마이그레이션 판정은 위 O-A-5 가 `origin/feat/photo-share-link` 기준으로 따로 맡는다.

## 판정 규칙

- auto 하나라도 실패 = 미완료
- manual 은 PR 본문에 "배포 후 미검증" 으로 목록화, 실패 시 티켓 재오픈
