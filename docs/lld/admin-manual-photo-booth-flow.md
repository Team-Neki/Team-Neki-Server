# 어드민 수동 등록 지점 관리

공통 구성과 계층 규칙은 [어드민 앱 요청 flow](admin-flow.md)를 따릅니다.

수동 등록 지점은 수집 사이트에 없어 관리자가 직접 넣는 포토부스입니다. 테이블 `TB_PHOTO_BOOTH_MANUAL`(V35)은 서버 Flyway 가 소유하고, Workflow enrich 가 매 실행 살아있는 행을 읽어 `tb_photo_booth_enriched` 에 `source_type = MANUAL`, `idx = manual-<id>` 로 싣습니다. 따라서 저장한 내용은 즉시 지도·검색에 보이지 않고 다음 enrich·stores-sync 실행 뒤에 반영됩니다.

## 구현 구조

`map/api`의 Controller·Dto·Mapper가 요청을 변환하고 `ManualPhotoBoothAdminFacade`가 트랜잭션 경계를 잡아 `:domain`의 `ManualPhotoBoothService`에 위임합니다. `ManualPhotoBoothService`는 apps:admin 만 쓰므로 `@Component`를 붙이지 않고 `DomainServiceConfig`에서 등록합니다(apps:api 는 `com.neki` 전체를 스캔하지만 이 리포지터리의 구현이 없습니다). `map/infra/persist`는 `ManualPhotoBoothRepository` 구현과 JPA·QueryDSL 조회를 소유합니다.

| Method | Path | 동작 |
| --- | --- | --- |
| GET | `/admin/photo-booth/manual` | 목록 조회 (brandId 필터, 최근 등록순) |
| POST | `/admin/photo-booth/manual` | 등록 |
| PATCH | `/admin/photo-booth/manual/{manualPhotoBoothId}` | 부분 수정 |
| DELETE | `/admin/photo-booth/manual/{manualPhotoBoothId}` | soft delete |

## 입력 규칙

- 좌표 : `longitude`(-180~180), `latitude`(-90~90). 경도·위도를 바꿔 넣는 실수는 위도 범위에서 400 으로 걸림
- 브랜드 : FK 는 soft delete 된 브랜드도 받으므로 파사드가 `BrandService.getBrand`로 살아있는 브랜드인지 먼저 확인함. 없거나 삭제된 브랜드는 400 `NOT_FOUND`
- 부분 수정 : 넘긴 필드만 바꿈. 하나도 넘기지 않거나 경도·위도 중 하나만 넘기면 400 `INVALID_PARAMETER`
- 응답 : 좌표는 `longitude`, `latitude` 숫자로 내려줌. apps:admin 은 JTS 에 의존하지 않으므로 엔티티가 `location`에서 꺼낸 값을 씀

## 삭제와 브랜드 참조

삭제는 `deleted_at`을 채우는 soft delete 이고 `@SQLRestriction("deleted_at IS NULL")`로 목록에서 빠집니다. enrich 도 `deleted_at IS NULL` 행만 실으므로 다음 실행부터 지도·검색에서 빠집니다. 브랜드 삭제 시의 참조 검사(`BrandReferenceRepositoryAdapter`)는 살아있는 수동 지점만 참조로 봅니다.

같은 브랜드·지점명의 중복 등록은 막지 않습니다. 중복 행은 enrich 에서 서로 다른 `manual-<id>` 지점이 되어 지도에 핀이 두 개 생길 수 있으므로, 등록 전에 목록에서 확인합니다.
