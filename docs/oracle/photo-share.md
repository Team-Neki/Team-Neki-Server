# 오라클 : 사진 공유 링크 (POST /api/media/shares, GET·HEAD /api/media/shares/{token})

발급 응답 `url` 은 공유 웹페이지 주소(`{app.share.web-url}/s/{token}[?{app.share.web-url-query}]`, 카톡 전송용. staging/local 은 `?env=dev`)이고, 이미지 바이너리는 api 의 `GET /api/media/shares/{token}` 입니다. 공유 기능은 media 도메인에 있고 `TB_SHARE_LINK` 는 `storage_key` 를 저장합니다(V50). TB_MEDIA 를 걷어낼 계획이라 media_id 는 쓰지 않습니다. 앱은 사진 목록·상세 응답의 `storageKey` 로 발급합니다.

이 문서는 사진 공유 링크 작업의 완료 판정 기준을 다룹니다. auto 는 명령이 판정하고, manual 은 배포 후 사람이 확인합니다. 명령은 저장소 루트에서 그대로 실행합니다.

## O-0. 공통

| id | 종류 | 판정 | 명령/절차 |
|---|---|---|---|
| O-0-1 | auto | 포맷 검사 통과 | `./gradlew spotlessCheck -q` 종료코드 0 |
| O-0-2 | auto | 테스트 전부 통과 | `./gradlew test -q` 종료코드 0 |
| O-0-3 | auto | 코드 산출물에 이모지 없음 (macOS BSD grep 은 `-P` 가 없어 perl 로 판정. macOS/Linux 공통) | `git diff origin/main...HEAD -- '*.kt' \| perl -CSD -ne '$c++ if /^\+.*[\x{1F300}-\x{1FAFF}\x{2600}-\x{27BF}]/; END { print $c+0 }'` = 0 |

## O-A. 엔드포인트

| id | 종류 | 판정 |
|---|---|---|
| O-A-1 | auto | 발급 E2E 통과 (본인 UPLOADED 인생네컷 media 만, 사진 상세 storageKey 로 발급, 재사용 시 같은 토큰에 만료를 발급 시점 +7일로 연장, 만료/삭제 링크 시 신규 발급, url = 공유 웹페이지 `https://neki-share.suitestudy.com/s/{token}` (test 프로필은 prod 와 같이 쿼리 없음), D-04(타인·삭제·비 PHOTO_BOOTH media), 비인증 403 D-996, 검증 오류) : `./gradlew :apps:api:test --tests 'com.neki.api.e2e.media.share.IssueShareLinkE2ETest' -q` 종료코드 0 |
| O-A-2 | auto | 조회 E2E 통과 (200 헤더, Security 캐시 헤더 미중복, 404/410, 사진 삭제(DELETE /api/photos) 410, 탈퇴 사용자 410, Accept: image/*, HEAD(스토리지 미조회), /file 캐시 헤더 불변) : `./gradlew :apps:api:test --tests 'com.neki.api.e2e.media.share.ViewSharedImageE2ETest' -q` 종료코드 0 |
| O-A-3 | auto | ArchUnit 통과 (share 는 media 도메인 소속, 별도 도메인으로 등록하지 않음) : `./gradlew :apps:api:test --tests 'com.neki.api.rule.ArchitectureRulesTest' -q` 종료코드 0 |
| O-A-4 | auto | 단위 테스트 통과 : `./gradlew :domain:test --tests 'com.neki.domain.media.*Share*' -q` 와 `./gradlew :apps:api:test --tests 'com.neki.api.media.*Share*' -q` 종료코드 0 |
| O-A-5 | auto | 마이그레이션은 V48(생성), V49(photo_id -> media_id), V50(media_id -> storage_key, TB_MEDIA storage_key 인덱스) 셋만 추가 : `git diff --name-only origin/main...HEAD -- modules/postgres \| grep -cE 'V(48\|49\|50)__'` = 3 |
| O-A-6 | auto | FileController/FileConverter 미수정 : `git diff --name-only origin/main...HEAD -- apps/api/src/main/kotlin/com/neki/api/media/api/controller/FileController.kt apps/api/src/main/kotlin/com/neki/api/media/api/dto/FileConverter.kt \| wc -l` = 0 |

## O-R. 릴리스

| id | 종류 | 판정 |
|---|---|---|
| O-R-1 | auto | CI 통과 : `gh pr checks feat/photo-share-link` 전부 pass |
| O-R-2 | manual | 배포 순서가 api(V48~V50 적용) -> admin, batch 이고, admin 과 batch 가 Flyway/JPA validate 를 통과해 정상 기동 |
| O-R-3 | manual | staging 에서 발급하면 응답 url 이 `https://neki-share.suitestudy.com/s/{token}?env=dev` 다. 이 url 을 카카오톡과 브라우저에서 열면 웹페이지가 개발 백엔드(`https://dev-yapp.suitestudy.com:4641/api/media/shares/{token}`)를 호출해 사진이 보인다. 같은 이미지 API 를 직접 `curl -I` 하면 200 이고 `X-Share-Expires-At` 이 `+09:00` 오프셋으로 발급 응답 expiresAt 과 같은 시각이다. prod 발급 url 에는 쿼리가 없다 |
| O-R-4 | manual | staging 에서 공유한 사진을 삭제한 뒤 같은 url(`?env=dev`)을 열면 웹이 만료 안내로 분기하고, 개발 백엔드 `GET /api/media/shares/{token}` 은 410 이다. 임의 토큰은 404 다 |
| O-R-5 | manual | Loki 에서 공유 이미지 요청의 `requestUri` 가 `/api/media/shares/{token}` 으로 마스킹돼 있고 토큰 원문이 없음 |
| O-R-6 | manual | 공유 웹페이지(nginx 같은 도메인 프록시) 경유 호출에서 200/404/410 분기가 동작. neki-share nginx 의 백엔드 proxy_pass 가 `/api/media/shares/{token}` 으로 바뀌어 있어야 한다 |

## 판정 규칙

- auto 하나라도 실패 = 미완료
- manual 은 PR 본문에 "배포 후 미검증" 으로 목록화, 실패 시 티켓 재오픈
