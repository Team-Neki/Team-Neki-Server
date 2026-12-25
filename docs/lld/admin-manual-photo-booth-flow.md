# 어드민 수동 등록 지점 관리

공통 구성과 계층 규칙은 [어드민 앱 요청 flow](admin-flow.md)를 따릅니다.

수동 등록 지점은 수집 사이트에 없어 관리자가 직접 넣는 포토부스입니다. 테이블 `TB_PHOTO_BOOTH_MANUAL`(V35)은 서버 Flyway 가 소유하고, Workflow enrich 가 매 실행 살아있는 행을 읽어 `tb_photo_booth_enriched` 에 `source_type = MANUAL`, `idx = manual-<id>` 로 싣습니다. 따라서 저장한 내용은 즉시 지도·검색에 보이지 않고 다음 enrich 실행 뒤에 반영됩니다.

## 구현 구조

`map/api`의 Controller·Dto·Mapper가 요청을 변환하고 `AdminManualPhotoBoothFacade`가 트랜잭션 경계를 잡아 `:domain`의 `ManualPhotoBoothService`에 위임합니다. `ManualPhotoBoothService`는 apps:admin 만 쓰므로 `@Component`를 붙이지 않고 `DomainServiceConfig`에서 등록합니다. `ManualPhotoBoothRepository` 구현(`ManualPhotoBoothRepositoryAdapter`)과 JPA·QueryDSL 조회는 구현이 하나뿐이라 layering-policy 대로 `:domain`의 `map/infra/persist`에 두고, admin 은 `@Import`와 `@EnableJpaRepositories`로 가져옵니다. `com.neki.domain`을 스캔하는 apps:api·apps:batch 에도 빈이 올라가지만 엔티티는 이미 두 앱의 스캔 범위라 추가로 요구하는 것은 없습니다.

| Method | Path | 동작 |
| --- | --- | --- |
| GET | `/admin/photo-booth/manual` | 목록 조회 (brandId 필터, 최근 등록순) |
| GET | `/admin/photo-booth/manual/{manualPhotoBoothId}` | 단건 조회. 없거나 삭제됐으면 400 `NOT_FOUND` |
| POST | `/admin/photo-booth/manual` | 등록 |
| PATCH | `/admin/photo-booth/manual/{manualPhotoBoothId}` | 부분 수정 |
| DELETE | `/admin/photo-booth/manual/{manualPhotoBoothId}` | soft delete |

목록·단건 항목의 `reflectedOnMap` 은 지금 지도에 마지막 수정 내용대로 나오는지입니다. 마지막 enrich 결과(`tb_photo_booth_enriched`)에 `source_type = MANUAL`, `idx = manual-<id>` 행이 있고, 그 행의 `collected_at` 이 지점의 `updated_at` 이후여야 합니다(Workflow 는 관리자 등록 지점의 `updated_at` 을 `collected_at` 으로 싣습니다). 지도 조회와 같이 살아있는 노출 브랜드와 좌표도 있어야 합니다. 그래서 이미 실린 지점을 수정하면 다음 enrich 전까지 false 이고, 브랜드를 지도에서 숨기면 false 입니다. 목록은 페이지의 지점을 모아 한 번에 확인합니다.

enrich 가 실은 전체 부스는 `GET /admin/photo-booth`(읽기 전용, `PhotoBoothAdminController` -> `AdminPhotoBoothFacade` -> `PhotoBoothRepository`)로 봅니다. 지도 조회와 달리 노출 여부·좌표로 거르지 않습니다. 브랜드는 brand 도메인의 `BrandService`로 읽어 platform(= 브랜드 코드)으로 붙이므로 살아있는 브랜드가 없는 부스도 브랜드 필드가 null 인 채로 나옵니다. brandId·keyword(지점명 부분일치)·sourceType 으로 거르고 지점명·platform·idx 순입니다. 도메인 규칙 없는 조회라 도메인 서비스 없이 파사드가 리포지터리를 바로 씁니다.

## 입력 규칙

- 좌표 : 한국 범위(`ManualPhotoBoothService`, 경도 124.5~132.0, 위도 33.0~38.6)만 받음. 경도·위도 뒤바꿈, 자릿수 오타(e.g. 12.70276), 0·0 은 400 `INVALID_PARAMETER`. enrich 는 좌표를 그대로 싣고 법정동을 못 붙이면 지역 검색에서 조용히 빼므로 저장 전에 막음
- 브랜드 : FK 는 soft delete 된 브랜드도 받으므로 파사드가 `BrandService.getBrand`로 살아있는 브랜드인지 먼저 확인함. 없거나 삭제된 브랜드는 400 `NOT_FOUND`
- 부분 수정 : 넘긴 필드만 바꿈. 하나도 넘기지 않거나 경도·위도 중 하나만 넘기면 400 `INVALID_PARAMETER`. `phone` 은 빈 문자열(`""`)이면 지움(null 은 변경 안 함)
- 브랜드 변경 불가 : enrich 가 `(tb_brand.code, manual-<id>)` 를 원천 키로 쓰고 즐겨찾기(`TB_FAVORITE_PHOTO_BOOTH`)가 이 키로 부스를 가리키므로, 브랜드를 바꾸면 기존 즐겨찾기가 짝을 잃음. 수정 요청은 `brandId` 를 받지 않고(보내도 무시) 삭제 후 다시 등록함
- 응답 : 좌표는 `longitude`, `latitude` 숫자로 내려줌. apps:admin 은 JTS 에 의존하지 않으므로 엔티티가 `location`에서 꺼낸 값을 씀

## 삭제와 브랜드 참조

삭제는 `deleted_at`을 채우는 soft delete 이고 `@SQLRestriction("deleted_at IS NULL")`로 목록에서 빠집니다. enrich 도 `deleted_at IS NULL` 행만 실으므로 다음 실행부터 지도·검색에서 빠집니다. 브랜드 삭제 시의 참조 검사(`BrandReferenceRepositoryAdapter`)는 `tb_photo_booth_manual` 에서는 살아있는 행만 참조로 봅니다. 다만 같은 검사가 `tb_photo_booth_enriched`(platform)도 보므로, 수동 지점을 지워도 다음 enrich 전까지는 enriched 행 때문에 브랜드 삭제가 400 `BRAND_IN_USE` 입니다.

같은 브랜드·지점명의 중복 등록은 막지 않습니다. 중복 행은 enrich 에서 서로 다른 `manual-<id>` 지점이 되어 지도에 핀이 두 개 생길 수 있으므로, 등록 전에 목록에서 확인합니다.
