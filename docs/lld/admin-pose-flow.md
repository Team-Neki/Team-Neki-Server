# 어드민 포즈 관리

공통 구성과 계층 규칙은 [어드민 앱 요청 flow](admin-flow.md)를 따릅니다.

## 구현 구조

`pose/api/controller`의 Controller가 `pose/api/dto`의 `PoseAdminConverter`로 요청을 Command·Query로 바꾸고, `PoseAdminFacade`가 트랜잭션 경계를 잡아 `:domain`의 `PoseService`에 위임합니다. Facade는 `pose/application/dto`의 `PoseAdminResult`를 반환하고 Converter가 이를 응답으로 바꿉니다. `PoseService`는 `BrandService`와 함께 `DomainServiceConfig`에서 명시적으로 등록합니다. `pose/infra/persist`는 admin용 `PoseRepository` 구현과 JPA·QueryDSL 조회를 소유합니다.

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

## 이미지 변경

`PATCH /admin/pose/{poseId}`의 body는 `{ "mediaId": n }`이며 mediaId는 필수입니다. `PoseService.updatePoseMedia`가 포즈를 조회하고 `Pose.changeMedia`로 교체합니다. dirty checking과 `@DynamicUpdate`로 media_id 변경을 저장합니다. 하나의 media는 한 포즈에만 연결합니다. 등록과 교체 모두 다른 포즈가 쓰는 mediaId면 400 `INVALID_PARAMETER`로 거부합니다. 지금 쓰는 mediaId를 그대로 보내면 이 검사를 하지 않습니다.

이미지 바이너리는 admin 서버를 거치지 않습니다. 관리자 세션으로 admin의 업로드 티켓을 발급받아 S3에 직접 올린 뒤, 권한이 있는 관리자가 mediaId를 포즈에 연결합니다.

```mermaid
sequenceDiagram
    participant A as 관리자 도구
    participant S3 as S3
    participant ADM as apps:admin
    participant DB as DB

    A->>ADM: POST /admin/media/upload (세션, POSE)
    ADM->>DB: Media 생성 (ownerId=업로더, adminManaged=true)
    ADM-->>A: mediaId + presigned URL
    A->>S3: PUT presigned URL (이미지 바이너리)
    A->>ADM: PATCH /admin/pose/{poseId} (다른 ADMIN도 가능)
    ADM->>DB: 관리자 미디어·POSE 타입·상태 확인
    ADM->>S3: INITIATED면 객체 존재 확인 (HEAD)
    ADM->>DB: Media를 UPLOADED로 전환
    ADM->>DB: pose.changeMedia(mediaId)
    ADM-->>A: 200 OK
```

admin은 mediaId가 없거나 관리자 업로드 미디어가 아니거나 POSE 타입이 아니거나 S3 업로드가 끝나지 않았으면 포즈 변경 전체를 롤백합니다. 등록·수정 권한은 현재 세션의 ADMIN 여부로 검사하며, 업로더의 `ownerId`와 일치할 필요는 없습니다. 이전 mediaId의 TB_MEDIA 레코드와 S3 객체는 정리하지 않습니다.
