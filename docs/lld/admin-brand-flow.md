# 어드민 브랜드 관리

공통 구성과 계층 규칙은 [어드민 앱 요청 flow](admin-flow.md)를 따릅니다.

## 구현 구조

`brand/api`의 Controller·Dto·Mapper가 요청을 변환하고 `AdminBrandFacade`가 트랜잭션 경계를 잡아 `:domain`의 `BrandService`에 위임합니다. `DomainServiceConfig`는 `BrandService`만 명시적으로 등록합니다. `BrandRepository` 구현(`BrandRepositoryAdapter`, QueryDSL 목록·검색 `BrandQueryRepository`)과 브랜드 참조 검사(`BrandReferenceRepositoryAdapter`)는 `:domain`의 `brand/infra/persist`에 있고 apps:api 와 같은 어댑터를 씁니다.

| Method | Path | 동작 |
| --- | --- | --- |
| GET | `/admin/brand` | 목록 조회 (supportsQr, exposeToMap 필터) |
| GET | `/admin/brand/search` | keyword 검색 |
| POST | `/admin/brand` | 등록 |
| PATCH | `/admin/brand/{brandId}` | 부분 수정 |
| DELETE | `/admin/brand/{brandId}` | soft delete |

목록 조회는 `CountedPage`를 사용하며 전체 건수와 전체 페이지 수를 반환합니다. 목록은 이미지 URL 대신 `storageKey`를 내려주고, 화면이 apps/api 의 공개 경로 `/file/image/{storageKey}`로 조립합니다. URL 을 내려주면 도메인이 바뀔 때 응답도 바뀌어야 하고, `mediaId`는 점진적으로 없앨 예정이라 화면이 기댈 식별자로 `storageKey`를 씁니다. 업로드가 확인된(`UPLOADED`) 미디어만 `storageKey`를 내려주고 그 밖에는 null 입니다. 삭제 필터는 `Brand`의 `@SQLRestriction`에 맡깁니다. 소프트 삭제 테스트는 JPA 조회 대신 native SQL로 행 존재와 media 연결을 확인합니다.

## 부분 수정과 이미지 변경

`PATCH /admin/brand/{brandId}`는 null 필드를 "변경하지 않음"으로 해석합니다.

- 넘긴 필드만 변경: name, storageKey, supportAndroidQr, supportIosQr, exposeToMap
- code 는 수집 원천 키와 즐겨찾기의 일부라 받지 않음 (요청에 넣어도 무시)
- 전부 null이면 `BrandCommand.UpdateBrand.hasNoChanges`가 `INVALID_PARAMETER`로 판정
- 엔티티 변경은 `Brand.updateInfo`가 담당하며 null 인자를 무시

이미지 바이너리는 admin 서버를 거치지 않습니다. 관리자 세션으로 admin의 업로드 티켓을 발급받아 S3에 직접 올린 뒤, 권한이 있는 관리자가 티켓의 `storageKey`로 브랜드에 연결합니다. admin API 는 이미지를 `storageKey`로만 주고받고 `mediaId`는 요청·응답에 없습니다. Facade 가 `MediaService.getMediaIds`로 mediaId 를 찾아 `TB_BRAND.media_id`에 저장합니다.

```mermaid
sequenceDiagram
    participant A as 관리자 도구
    participant S3 as S3
    participant ADM as apps:admin
    participant DB as DB

    A->>ADM: POST /admin/media/upload (세션, LOGO)
    ADM->>DB: Media 생성 (ownerId=업로더, adminManaged=true)
    ADM-->>A: storageKey + presigned URL
    A->>S3: PUT presigned URL (이미지 바이너리)
    A->>ADM: PATCH /admin/brand/{brandId} storageKey (다른 ADMIN도 가능)
    ADM->>DB: storageKey 로 Media 조회 (없으면 UPLOAD_FAILED)
    ADM->>DB: 관리자 미디어·LOGO 타입·상태 확인
    ADM->>S3: INITIATED면 크기·형식 확인 (HEAD + 앞 12바이트)
    ADM->>DB: Media를 UPLOADED로 전환
    ADM->>DB: brand.updateInfo(mediaId)
    ADM-->>A: 200 OK
```

이미지 변경은 dirty checking으로 반영됩니다. storageKey 에 해당하는 미디어가 없거나 관리자 업로드 미디어가 아니거나 LOGO 타입이 아니거나 S3 업로드가 끝나지 않았거나, 객체가 1MiB(`MediaService.ADMIN_UPLOAD_MAX_BYTES`)를 넘거나, 실제 바이트 형식(매직 넘버)이 선언한 Content-Type 과 다르면 브랜드 변경 전체를 롤백합니다. 등록·수정·삭제 권한은 현재 세션의 ADMIN 여부로 검사하며, 업로더의 `ownerId`와 일치할 필요는 없습니다. 이전 로고의 TB_MEDIA 레코드와 S3 객체는 정리하지 않습니다.

거부한 객체는 S3 에서 지웁니다(등록된 적 없는 `INITIATED` 미디어라 안전). 확정 뒤 presigned URL 이 만료되기 전(10분)에 같은 URL 로 다시 PUT 하면 검사 없이 객체가 바뀌는데, 이는 받아들이는 한계입니다. 막아야 하면 presigned POST 의 `content-length-range` 처럼 S3 가 크기를 강제하는 방식을 검토합니다.
