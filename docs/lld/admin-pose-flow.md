# 어드민 포즈 관리

공통 구성과 계층 규칙은 [어드민 앱 요청 flow](admin-flow.md)를 따릅니다.

## 구현 구조

`pose/api/controller`의 Controller가 `pose/api/dto`의 `PoseAdminConverter`로 요청을 Command·Query로 바꾸고, `AdminPoseFacade`가 트랜잭션 경계를 잡아 `:domain`의 `PoseService`에 위임합니다. Facade는 `pose/application/dto`의 `AdminPoseResult`를 반환하고 Converter가 이를 응답으로 바꿉니다. `PoseService`는 `BrandService`와 함께 `DomainServiceConfig`에서 명시적으로 등록합니다. `PoseRepository` 구현(`PoseRepositoryAdapter`)과 어드민 목록 조회(`PosesQueryRepository.findAll`·`count`)는 `:domain`의 `pose/infra/persist`에 있고 apps:api 와 같은 어댑터를 씁니다.

| Method | Path | 동작 |
| --- | --- | --- |
| GET | `/admin/pose` | 목록 조회 (headCount·relation 필터) |
| POST | `/admin/pose` | 일괄 등록 |
| PATCH | `/admin/pose/{poseId}` | 이미지 교체 |
| DELETE | `/admin/pose/{poseId}` | soft delete |

목록 조회는 `CountedPage`를 사용하며 전체 건수와 전체 페이지 수를 반환합니다. 목록은 이미지 URL 대신 `storageKey`를 내려주고, 화면이 apps/api 의 공개 경로 `/file/image/{storageKey}`로 조립합니다. URL 을 내려주면 도메인이 바뀔 때 응답도 바뀌어야 하고, `mediaId`는 점진적으로 없앨 예정이라 화면이 기댈 식별자로 `storageKey`를 씁니다. 업로드가 확인된(`UPLOADED`) 미디어만 `storageKey`를 내려주고 그 밖에는 null 입니다. 정렬은 `createdAt` 내림차순이고, 일괄 등록으로 `createdAt`이 같은 행은 `id` 내림차순으로 정합니다. 일괄 등록은 한 번에 10건까지 받습니다. 미디어마다 S3 객체를 확인하는 동안 트랜잭션을 잡으므로 업로드 티켓 발급 상한과 같게 둡니다. 사용자 컨텍스트(스크랩, 정렬)가 필요한 API 전용 조회는 admin 어댑터에서 지원하지 않습니다.

등록 항목은 `relation`(FRIEND·COUPLE·SSUM)과 `sourceKey`(PM 원본 키)를 선택으로 받으며 검증은 apps/api `/api/poses/admin/upload` 와 같습니다. relation 은 2인 포즈에만 붙고, sourceKey 가 요청 안에서 겹치거나 형식이 틀리면 400 `INVALID_PARAMETER`, 이미 등록된 키가 하나라도 있으면 409 `CONFLICT_POSE_SOURCE_KEY`(D-18)로 요청 전체를 거부합니다. 등록은 한 트랜잭션이라 거부되면 media 확인도 함께 롤백됩니다. 같은 키를 동시에 등록해 사전 검사를 둘 다 통과하면 나중 요청이 DB UNIQUE 에서 실패하며, 이것도 409 D-18 로 바꿔 내려줍니다. sourceKey 는 정규화하지 않으므로 빈 문자열(`""`)은 형식 오류로 400 입니다. 입력하지 않은 sourceKey 는 필드를 빼거나 null 로 보냅니다. 목록은 `relation`, `sourceKey`, 정렬 기준과 같은 `createdAt`을 내려줍니다.

관리자 공동 관리 포즈의 userId는 null로 저장합니다. 업로더는 `TB_MEDIA.owner_id`에 남습니다. `TB_POSE.user_id` NULL 허용 마이그레이션은 main의 `V30__alter_pose_user_id_nullable.sql`에 있으므로 중복 마이그레이션을 추가하지 않습니다.

## 삭제

`DELETE /admin/pose/{poseId}`는 `TB_POSE.deleted_at`을 채우는 soft delete 입니다(V50). `Pose`의 `@SQLRestriction("deleted_at IS NULL")`로 어드민 목록과 앱의 목록·상세·랜덤·스크랩 목록에서 함께 빠집니다. 사용자 스크랩 행과 media 는 지우지 않습니다. `uk_pose_source_key`는 살아있는 행에만 거는 partial unique index 라 삭제된 포즈의 sourceKey 는 다시 등록할 수 있고, 사전 검사(`findExistingSourceKeys`)도 같은 범위를 봅니다. 없거나 이미 삭제된 포즈는 400 `NOT_FOUND`입니다.

삭제는 `[AdminPoseDelete] poseId sourceKey mediaId adminId` INFO 로그를 남깁니다. 복구 API 는 없고 수동 SQL 로 되돌립니다. 복구 UPDATE 는 등록 때의 사전 검사(`findExistingSourceKeys`, `validateMediaNotInUse`)를 거치지 않으므로 아래 순서로 합니다.

1. 같은 sourceKey 를 쓰는 살아있는 포즈가 있는지 확인합니다. 있으면 partial unique index 에 걸려 복구가 실패하므로 그 포즈를 먼저 정리합니다.
2. 같은 media 를 쓰는 살아있는 포즈가 있는지 확인합니다. `TB_POSE`에는 `media_id` 유일성 제약이 없어 복구는 성공하지만, 두 포즈가 같은 이미지를 가리키게 되고 한쪽 media 를 정리하면 다른 쪽 이미지도 사라집니다. sourceKey 가 null 인 포즈도 해당합니다. 아래가 0건이 아니면 그 포즈를 먼저 정리합니다.
   ```sql
   SELECT p.id FROM tb_pose p
   WHERE p.media_id = (SELECT media_id FROM tb_pose WHERE id = :poseId)
     AND p.id <> :poseId
     AND p.deleted_at IS NULL;
   ```
3. 복구합니다 : `UPDATE tb_pose SET deleted_at = NULL WHERE id = :poseId;`

삭제된 포즈의 media 는 재등록에 다시 쓸 수 있습니다. `validateMediaNotInUse` 도 `@SQLRestriction` 으로 살아있는 포즈만 보므로, 삭제 후 같은 storageKey 로 다시 등록해 headCount·relation 을 정정할 수 있습니다. 그 대신 삭제된 행과 살아있는 행이 같은 media 를 가리킬 수 있으므로, 삭제된 포즈의 media·S3 객체를 정리할 때는 `deleted_at IS NULL` 인 포즈가 같은 `media_id` 를 참조하는지 먼저 확인합니다.

삭제는 앱 목록에서 포즈를 빼는 것이고 이미지를 내리지는 않습니다. apps/api 의 `/file/image/{storageKey}` 는 공개 경로라 포즈·media 상태를 보지 않으므로, 이미 URL 을 받은 클라이언트에는 이미지가 계속 내려갑니다. 부적절한 이미지를 차단해야 하면 삭제에 더해 아래를 수동으로 합니다.

1. 살아있는 포즈가 같은 media 를 참조하지 않는지 확인 : `SELECT id FROM tb_pose WHERE media_id = ? AND deleted_at IS NULL` 이 0건
2. S3 객체 삭제 : `aws s3api delete-object --bucket "$BUCKET" --key "<storage_key>"`
3. 캐시 만료 대기 : 응답의 `Cache-Control` 과 서버 바이너리 캐시(POSE 는 `MediaType.POSE.cacheTtl` 24시간)가 지날 때까지 기존 URL 이 응답할 수 있음

## 이미지 변경

`PATCH /admin/pose/{poseId}`의 body는 `{ "storageKey": "pose/..." }`이며 storageKey는 필수입니다. `PoseService.updatePoseMedia`가 포즈를 조회하고 `Pose.changeMedia`로 교체합니다. dirty checking과 `@DynamicUpdate`로 media_id 변경을 저장합니다. 하나의 media는 한 포즈에만 연결합니다. 등록과 교체 모두 다른 포즈가 쓰는 이미지면 400 `INVALID_PARAMETER`로 거부합니다. 지금 쓰는 이미지의 storageKey를 그대로 보내면 이 검사를 하지 않습니다.

이미지 바이너리는 admin 서버를 거치지 않습니다. 관리자 세션으로 admin의 업로드 티켓을 발급받아 S3에 직접 올린 뒤, 권한이 있는 관리자가 티켓의 `storageKey`로 포즈에 연결합니다. admin API 는 이미지를 `storageKey`로만 주고받고 `mediaId`는 요청·응답에 없습니다. Facade 가 `MediaService.getMediaIds`로 mediaId 를 찾아 `TB_POSE.media_id`에 저장합니다.

```mermaid
sequenceDiagram
    participant A as 관리자 도구
    participant S3 as S3
    participant ADM as apps:admin
    participant DB as DB

    A->>ADM: POST /admin/media/upload (세션, POSE)
    ADM->>DB: Media 생성 (ownerId=업로더, adminManaged=true)
    ADM-->>A: storageKey + presigned URL
    A->>S3: PUT presigned URL (이미지 바이너리)
    A->>ADM: PATCH /admin/pose/{poseId} storageKey (다른 ADMIN도 가능)
    ADM->>DB: storageKey 로 Media 조회 (없으면 UPLOAD_FAILED)
    ADM->>DB: 관리자 미디어·POSE 타입·상태 확인
    ADM->>S3: INITIATED면 크기·형식 확인 (HEAD + 앞 12바이트)
    ADM->>DB: Media를 UPLOADED로 전환
    ADM->>DB: pose.changeMedia(mediaId)
    ADM-->>A: 200 OK
```

admin은 storageKey 에 해당하는 미디어가 없거나 관리자 업로드 미디어가 아니거나 POSE 타입이 아니거나 S3 업로드가 끝나지 않았거나, 객체가 1MiB(`MediaService.ADMIN_UPLOAD_MAX_BYTES`)를 넘거나, 실제 바이트 형식(매직 넘버)이 선언한 Content-Type 과 다르면 포즈 변경 전체를 롤백합니다. 등록·수정 권한은 현재 세션의 ADMIN 여부로 검사하며, 업로더의 `ownerId`와 일치할 필요는 없습니다. 이전 이미지의 TB_MEDIA 레코드와 S3 객체는 정리하지 않습니다.

거부한 객체는 S3 에서 지웁니다(등록된 적 없는 `INITIATED` 미디어라 안전). 확정 뒤 presigned URL 이 만료되기 전(10분)에 같은 URL 로 다시 PUT 하면 검사 없이 객체가 바뀌는데, 이는 받아들이는 한계입니다. 막아야 하면 presigned POST 의 `content-length-range` 처럼 S3 가 크기를 강제하는 방식을 검토합니다.
