# 어드민 검색 사전과 버전 발행

이 문서는 관리자가 카테고리별 검색 사전을 관리하고, 사전을 불변 버전으로 만들어 S3 에 발행·롤백하는 구조에 대해 다룹니다.

공통 구성과 계층 규칙은 [어드민 앱 요청 flow](admin-flow.md)를 따릅니다. 발행된 파일을 읽는 검색 서버·Workflow 연동은 다음 단계이며 이 문서의 범위가 아닙니다.

## 구현 구조

사전은 카테고리 -> 키워드 -> 변형어(동의어·오타·축약어) 구조입니다. 발행은 기능 공통 구조로, 테이블의 `feature` 컬럼(코드 enum `PublicationFeature`, 지금은 `DICTIONARY`뿐)으로 기능을 나눕니다. 기능별 본문은 `AdminPublicationFacade.snapshot` 한 곳에서 만들고, 버전 번호·S3 업로드·활성 버전·이력은 `PublicationService`가 기능과 무관하게 처리합니다.

```text
사전  : DictionaryAdminController -> DictionaryAdminConverter -> AdminDictionaryFacade -> DictionaryService -> DictionaryRepositoryAdapter
발행  : PublicationAdminController -> PublicationAdminConverter -> AdminPublicationFacade -> PublicationService -> PublicationRepositoryAdapter
                                                                                                             -> PublicationStorage (S3)
스케줄 : PublicationReconcileScheduler -> AdminPublicationFacade.reconcile -> PublicationService.reconcile
```

- `DictionaryService`, `PublicationService` : apps:admin 만 쓰므로 `@Component` 없이 `DomainServiceConfig`에서 등록
- 어댑터 : `DictionaryRepositoryAdapter`·`DictionaryQueryRepository`·`PublicationRepositoryAdapter`는 `AdminApplication`의 `@Import`, JPA 리포지터리는 `@EnableJpaRepositories`로 가져옴
- `PublicationStorage` : `S3PublicationStorageAdapter`(`!test`)가 `aws.s3.bucket`에 쓰고, 테스트는 `FakePublicationStorageConfig`의 메모리 저장소를 씀. `S3Client`는 `:modules:aws`의 `S3MediaStorageConfig` 것을 함께 씀(별도 timeout 설정 없음)
- 생성자 이메일(`createdBy`, `actor`) : `AdminAccountService.findActiveAdminAccount`로 id 마다 조회함. 관리자 수가 적어 일괄 조회를 두지 않음

## 테이블 (V55)

| 테이블 | 역할 | 주요 제약 |
| --- | --- | --- |
| `TB_DICTIONARY_CATEGORY` | 카테고리. 브랜드·지점명·지하철을 순서대로 넣어 둠 | `name` UNIQUE |
| `TB_DICTIONARY_TERM` | 키워드와 변형어. 변형어는 `keyword_id`로 키워드 행을 가리킴 | `UNIQUE(category_id, term)`, `term_type` CHECK, `(term_type = 'KEYWORD') = (keyword_id IS NULL)`, `keyword_id` FK `ON DELETE CASCADE` |
| `TB_PUBLICATION` | 기능별 발행 설정과 활성 버전. `('DICTIONARY', 'search/dictionary', false, 60)`을 넣어 둠 | PK `feature`, `active_version_id` FK |
| `TB_PUBLICATION_VERSION` | 본문 전체를 담는 불변 스냅샷 | `UNIQUE(feature, version)` |
| `TB_PUBLICATION_HISTORY` | 업로드 시도 이력. 성공·실패 모두 남김 | `action`·`result` CHECK, `(feature, created_at DESC)` 인덱스 |

활성 버전은 S3 매니페스트 파일 없이 `TB_PUBLICATION.active_version_id`가 가리킵니다. S3 에는 버전 본문만 둡니다. 사전 행은 참조하는 곳이 없어 hard delete 합니다.

## API

모든 경로는 세션 인증과 ADMIN 권한이 필요하고 응답은 `BaseResponse { resultCode, message, data }`입니다. 발행 경로의 `{feature}`는 기능 이름 소문자(`dictionary`)이며 모르는 값은 400 `D-01`입니다.

| Method | Path | 동작 |
| --- | --- | --- |
| GET | `/admin/dictionary/categories` | 카테고리 목록 (id 오름차순, `keywordCount` 포함) |
| POST | `/admin/dictionary/categories` | 카테고리 추가 (201) |
| PATCH | `/admin/dictionary/categories/{categoryId}` | 이름 변경 |
| DELETE | `/admin/dictionary/categories/{categoryId}` | 삭제. 키워드가 있으면 400 `D-23` |
| GET | `/admin/dictionary/categories/{categoryId}/keywords` | 키워드 목록 (`query`, `page`, `size`) |
| POST | `/admin/dictionary/categories/{categoryId}/keywords` | 키워드 추가 (201) |
| PUT | `/admin/dictionary/keywords/{keywordId}` | 키워드 글자와 세 목록을 통째로 교체 |
| DELETE | `/admin/dictionary/keywords/{keywordId}` | 키워드 삭제. 변형어도 함께 지움 |
| POST | `/admin/dictionary/keywords/bulk` | 키워드 일괄 등록 (CSV 업로드용, BACKEND-331) |
| GET | `/admin/publications/{feature}` | 발행 설정과 활성 버전 |
| PATCH | `/admin/publications/{feature}` | `s3Prefix`·`scheduleEnabled`·`scheduleIntervalMinutes` 중 넘긴 값만 변경 |
| GET | `/admin/publications/{feature}/versions` | 버전 목록 (버전 내림차순) |
| POST | `/admin/publications/{feature}/versions` | 지금 사전으로 버전 만들기 (201) |
| POST | `/admin/publications/{feature}/versions/{version}/publish` | 버전 발행·롤백 |
| GET | `/admin/publications/{feature}/history` | 발행 이력 (최신순) |

목록은 `CountedPage`로 `totalCount`·`totalPages`를 내려주며 `page`는 0부터, `size`는 1~100(기본 20)입니다.

## 입력 규칙

- 공백 : 모든 글자는 앞뒤 공백만 지움. 대소문자 통일·안쪽 공백 정리 같은 다른 정규화는 하지 않음 (관리자가 입력한 그대로 보여야 함)
- 길이 : 카테고리 이름 1~50자, 용어 1~100자, 목록마다 50개 이하. 지운 뒤 길이로 판단하며 어기면 400 `D-01`
- 유일성 : 카테고리 안에서 키워드와 변형어를 통틀어 글자 그대로 UNIQUE. `Photo`와 `photo`는 다른 글자이고, 다른 카테고리와는 겹쳐도 됨
- 요청 안 중복 : 키워드와 세 목록을 통틀어 같은 글자가 두 번 나오면 400 `D-01`
- 충돌 : 다른 키워드의 용어와 겹치면 409 `D-21`. 사전 조회 없이 `uk_dictionary_term_category_term` 위반을 바꿔 내려주므로 동시 등록도 같은 응답임
- 동시 수정 : 키워드 행에 `@Version`(`version` 컬럼)을 둔다. 같은 키워드를 동시에 수정·삭제하면 나중 요청의 `UPDATE`·`DELETE ... WHERE version = ?`가 0 행이 되어 409 `D-25`이고, 그 요청의 변형어 삭제·추가도 함께 롤백됨. 변형어만 바뀐 수정도 키워드 수정 시각을 바꾸므로 버전 검사를 거침
- 수정 : 변형어 삭제 -> 키워드 글자 변경(flush) -> 새 변형어 저장 순서. 이 순서라 자기 기존 용어를 그대로 두거나 키워드·변형어 자리를 바꿔도 됨. 키워드 `updatedAt`은 변형어만 바뀌어도 갱신
- 일괄 등록 : `rows` 1~1000행, 행마다 `category`(이름)·`keyword`·세 목록. CSV 파싱은 어드민 웹이 한다. 같은 카테고리에 같은 키워드가 있으면 세 목록을 통째로 바꾸고(`updated`), 없으면 추가(`created`). 없는 카테고리, 글자 규칙 위반, 다른 키워드의 용어와 겹침, 다른 행과 겹침이 한 행이라도 있으면 아무것도 저장하지 않고 200 에 `errors: [{ row, message }]`를 준다. `row`는 `rows`의 1부터 센 순번. 같은 요청에서 다른 키워드도 함께 바꿔 겹침이 풀리는 경우는 따지지 않고 오류로 본다
- 검색 : `query`는 앞뒤 공백을 지우고, 키워드나 변형어 중 하나라도 대소문자 무시 부분일치하면 남김. `%`·`_`는 글자 그대로 찾음. 데이터는 바꾸지 않음
- 발행 설정 : `s3Prefix`는 앞뒤 공백과 끝 슬래시를 지운 뒤 `^[A-Za-z0-9][A-Za-z0-9/_.-]{0,199}$`이고 `//`가 없어야 함. `scheduleIntervalMinutes`는 1~1440. `note`는 앞뒤 공백을 지운 뒤 255자 이하이며 비면 null

| 코드 | HTTP | 상황 |
| --- | --- | --- |
| `D-01` `INVALID_PARAMETER` | 400 | 입력 규칙 위반, 모르는 `{feature}` |
| `D-04` `NOT_FOUND` | 400 | 없는 카테고리·키워드·버전 |
| `D-21` `CONFLICT_DICTIONARY_TERM` | 409 | 같은 카테고리의 다른 키워드·변형어와 글자가 겹침 |
| `D-22` `CONFLICT_DICTIONARY_CATEGORY_NAME` | 409 | 이미 있는 카테고리 이름 |
| `D-23` `DICTIONARY_CATEGORY_NOT_EMPTY` | 400 | 키워드가 있는 카테고리 삭제 |
| `D-24` `PUBLICATION_UPLOAD_FAILED` | 503 | S3 업로드 실패 |
| `D-25` `CONFLICT_DICTIONARY_KEYWORD_MODIFIED` | 409 | 다른 요청이 먼저 수정하거나 삭제한 키워드 |

## 버전 본문

버전 만들기는 지금 사전 전체를 아래 JSON 으로 `TB_PUBLICATION_VERSION.content`에 저장합니다. 버전 번호는 기능별 최댓값 + 1 이고, `TB_PUBLICATION` 행을 `SELECT ... FOR UPDATE`로 잡고 번호를 매기므로 동시에 만들어도 번호가 겹치지 않습니다. `UNIQUE(feature, version)`은 그 뒤의 안전망입니다.

```json
{
  "feature": "DICTIONARY",
  "version": 7,
  "createdAt": "2026-12-02T10:00:00+09:00",
  "categories": [
    {
      "id": 1,
      "name": "브랜드",
      "keywords": [
        { "keyword": "인생네컷", "synonyms": [], "typos": ["인셍네컷"], "abbreviations": ["인네컷"] }
      ]
    }
  ]
}
```

- 순서 : 키 순서 고정, 카테고리 id 오름차순, 키워드 글자 오름차순(DB 정렬 규칙과 무관하게 코드에서 정렬), 변형어 등록순(id 오름차순)
- `createdAt` : Asia/Seoul 오프셋의 ISO-8601 (초 단위)
- `checksum` : 본문 UTF-8 바이트의 sha256 hex. `sizeBytes`는 같은 바이트 수
- 직렬화 : 앱 `ObjectMapper` 설정이 바뀌어도 형식이 따라 바뀌지 않게 별도 `ObjectMapper`를 씀

같은 사전이면 `version`과 `createdAt` 말고는 같은 문자열이 나옵니다. 다만 `createdAt`이 본문에 들어가므로 두 버전의 checksum 은 다릅니다.

## 발행과 롤백

발행은 버전 본문을 `{s3Prefix}/versions/{version}/dictionary.json`에 올립니다(`Content-Type: application/json; charset=utf-8`, 사용자 메타데이터 `sha256=<checksum>`). **활성 버전과 버전의 `s3_key`는 업로드에 성공한 뒤에만 바꿉니다.**

```mermaid
sequenceDiagram
    participant W as 어드민 웹
    participant F as AdminPublicationFacade
    participant S as PublicationService
    participant DB as PostgreSQL
    participant S3

    W->>F: POST /admin/publications/dictionary/versions/{version}/publish
    F->>S: publish (transactionRunner.run)
    S->>DB: TB_PUBLICATION SELECT ... FOR UPDATE
    S->>DB: 대상 버전, 활성 버전 번호 조회
    S->>S3: PutObject {s3Prefix}/versions/{version}/dictionary.json
    alt 업로드 성공
        S->>DB: version.s3_key, active_version_id 갱신
        S->>DB: HISTORY (PUBLISH 또는 ROLLBACK, SUCCESS)
    else 업로드 실패
        S->>DB: HISTORY (PUBLISH 또는 ROLLBACK, FAILURE, message)
    end
    S-->>F: 이력 (트랜잭션 커밋)
    alt FAILURE
        F-->>W: 503 D-24
    else SUCCESS
        F->>DB: 발행 설정 다시 조회 (readOnly)
        F-->>W: 200 발행 설정
    end
```

- 이력 종류 : 활성 버전이 있고 대상 버전 번호가 그보다 낮으면 `ROLLBACK`, 그 밖은 `PUBLISH`. 롤백은 낮은 버전을 다시 발행하는 것과 같음
- 재발행 : 활성 버전을 다시 발행해도 다시 올리고 `PUBLISH`를 남김. prefix 를 바꾼 뒤 새 위치에 올릴 때 씀
- prefix 변경 : 설정만 바꾸고 바로 올리지 않음. 다음 수동 발행이나 스케줄 실행이 새 prefix 에 씀. 이전 prefix 의 객체는 지우지 않음
- 락 : 같은 기능의 버전 만들기·발행·스케줄 실행·설정 변경은 `TB_PUBLICATION` 행 락으로 줄 세움. 설정 변경도 락을 잡아야 진행 중인 발행이 바꾼 활성 버전을 덮어쓰지 않음. S3 호출 동안 락과 DB 커넥션을 잡지만 S3 클라이언트의 `apiCallTimeout`(10초)이 상한이고 관리자 수동 조작과 분 단위 스케줄뿐이라 감수함

## 스케줄러

`PublicationReconcileScheduler`는 매분(cron `0 * * * * *`) 기능마다 아래를 합니다. 기능마다 트랜잭션이 나뉘고, 한 기능이 실패해도 로그만 남기고 다음 기능으로 넘어갑니다.

1. `TB_PUBLICATION` 행을 `FOR UPDATE`로 잡고 `schedule_enabled`, 활성 버전 존재, `last_scheduled_at`이 null 이거나 주기 이상 지났는지 확인합니다. 아니면 아무것도 하지 않습니다.
2. `last_scheduled_at`을 실행 시각(분 단위로 자름)으로 갱신합니다. 초 단위 흔들림으로 주기가 1분씩 밀리지 않게 하기 위해서입니다.
3. 지금 prefix 아래 활성 버전 키를 HEAD 해서 `sha256` 메타데이터가 버전 checksum 과 같으면 이력 없이 끝냅니다.
4. 객체가 없거나(404) 메타데이터가 다르면 다시 올리고 `SCHEDULED` 이력(`SUCCESS` 또는 `FAILURE`)을 남깁니다.
5. HEAD 가 404 말고 다른 이유(403 권한 등)로 실패하면 S3 상태를 모르므로 올리지 않고 ERROR 로그만 남깁니다. 이력을 남기면 권한 문제가 풀릴 때까지 주기마다 쌓여 수동 발행·롤백 이력이 묻히기 때문입니다.

분산 락은 없습니다. admin-api 는 replica 1 개이고, 롤링 업데이트로 두 pod 가 잠깐 겹쳐도 행 락과 주기 재확인으로 보통 한쪽만 올립니다. 두 번 올리더라도 같은 키에 같은 본문이라 결과가 같습니다. replica 를 늘리면 ShedLock 같은 락을 두어야 합니다. 테스트 프로파일은 `admin.publication.reconcile-cron: "-"`로 스케줄을 끄고 메서드를 직접 부릅니다.

## 실패 시 동작

- 수동 발행 업로드 실패 : `FAILURE` 이력(예외 메시지 500자까지)을 커밋한 뒤 503 `D-24`. 활성 버전과 `s3_key`는 그대로
- 스케줄 업로드 실패 : `SCHEDULED`·`FAILURE` 이력을 남기고 다음 주기에 다시 시도함. 스케줄러는 멈추지 않음
- 사전 쓰기 충돌 : 트랜잭션 전체를 롤백하고 409. 키워드 행만 남는 일은 없음
- DB 오류 : 공통 `DataAccessException` 처리로 503 `D-99`

## 배포 순서

- 마이그레이션은 apps/migration Job(Deploy Migration workflow)이 적용하고 api·admin-api 는 `validate`만 함. **V55 를 Job 으로 먼저 적용한 뒤 admin-api 를 배포해야 함.** 순서가 바뀌면 admin-api 가 기동하지 않음
- `out-of-order: false`라 V52~V54(공유 링크·포즈 인덱스·media unique)가 main 에 먼저 들어가 이 작업은 V55 를 씀. staging DB 는 V54 까지 적용돼 있어 그대로 이어 적용됨
- V55 는 앱 코드와 분리한 마이그레이션 PR 로 먼저 머지하고 Deploy Migration(staging -> prod)을 돌린 뒤 앱 PR 을 머지함
- S3 쓰기는 기존 `aws.s3` 자격 증명과 버킷을 그대로 씀. IAM 정책이 prefix 단위로 제한되어 있으면 `search/dictionary/*`의 `PutObject`·`GetObject`(HEAD) 권한을 추가해야 함
- 스케줄은 기본으로 꺼져 있음(`schedule_enabled = false`). 첫 버전을 발행한 뒤 필요하면 켬

## 다음 단계

검색 서버와 Workflow 가 활성 버전 파일을 읽는 연동은 다음 단계입니다. 활성 버전의 단일 기준이 DB 이므로, 소비자는 활성 버전 키(`TB_PUBLICATION.active_version_id` -> `TB_PUBLICATION_VERSION.s3_key`)를 어떻게 전달받을지부터 정해야 합니다.

- 같은 DB 에 붙는 소비자(apps/batch 의 searchIndexJob 등)는 S3 없이 `TB_PUBLICATION_VERSION.content` 를 바로 읽을 수 있습니다. checksum 도 같은 행에 있습니다.
- S3 에서 읽는 소비자는 현재 prefix 로 키를 다시 만들지 말고 `s3_key` 를 씁니다. prefix 를 바꾼 직후에는 둘이 다릅니다.
- 같은 term 이 다른 카테고리에 동시에 있을 수 있으므로 소비자는 카테고리 단위로 확장합니다.
