# 어드민 콜라보 관리

공통 구성과 계층 규칙은 [어드민 앱 요청 flow](admin-flow.md)를 따릅니다.

콜라보(브랜드 소식)는 Workflow 가 매일 수집해 `TB_COLLABORATION`에 반영합니다. 제목과 기간은 원문에서 규칙으로 뽑으므로 틀릴 수 있고, 관리자는 이 API 로 확인해 고치거나 숨깁니다. 고친 값은 `admin_*` 컬럼(V56, V58)에 따로 저장되어 다음 수집이 덮지 않습니다.

| Method | Path | 동작 |
| --- | --- | --- |
| GET | `/admin/collaboration` | 목록. 숨긴 콜라보 포함, 원문 게시일 최신순 (brandId, hidden, status, keyword 필터). 브랜드 필터 선택지로 쓸 `brands`(브랜드별 건수)를 함께 내려줌 |
| GET | `/admin/collaboration/{collaborationId}` | 상세. 수집한 값(`collected`)과 관리자 값(`admin`)을 나눠 내려줌 |
| PUT | `/admin/collaboration/{collaborationId}` | 관리자 값 전체 저장. 응답은 상세와 같음 |

## 앱에 보이는 값

- 제목·본문 : 관리자 값이 있으면 그 값, 없으면 수집한 값. 제목이 둘 다 없으면 앱은 브랜드 이름을 보여주고, 이 API 는 제목이 없다는 것을 알 수 있게 null 로 내려줌
- 기간 : `period`를 저장하면 시작일·종료일을 null 까지 그대로 씀(`admin_period_override`). 종료일 null 은 끝나지 않는 상시임. `period`가 null 이면 수집한 기간을 씀
- 상태 : 앱 API 와 같은 `Collaboration.statusOn`으로 계산함. 목록의 title·startDate·endDate·status 도 앱에 보이는 값임

## 목록 필터

- 상태 : 날짜와 오늘로 계산하는 값이라 저장돼 있지 않음. hidden·keyword 에 맞는 전체를 읽어 `statusOn`으로 거름. 같은 규칙을 SQL 로 한 벌 더 두면 앱과 어긋날 수 있음
- `brands` : brandId 를 뺀 나머지 조건 기준이라 브랜드를 골라도 선택지가 줄지 않음. 0건인 브랜드는 빠짐

## 저장 규칙

- 부분 수정이 아니라 관리자 값 전체를 바꿈. 부분 수정이면 "안 보냄"과 "수집한 값으로 되돌림"을 null 로 구분할 수 없음. 상세의 `admin`이 요청과 같은 모양이라 그대로 고쳐 보내면 됨. 숨김만 바꿀 때도 전체를 보내야 하며, 빠뜨린 값은 지워짐
- 엔티티에서 Workflow 가 쓰는 컬럼은 `updatable = false`임. 관리자가 저장하는 사이 Workflow 가 다시 반영해도 옛 값으로 덮지 않음
- `updated_at`은 Workflow 의 마지막 반영 일시라 바꾸지 않음. 고친 사람과 바꾸기 전 관리자 값은 `[AdminCollaborationOverride]` 로그로 남김
- 시작일이 종료일보다 늦으면 400 `D-01`, 없는 콜라보면 400 `D-04`
