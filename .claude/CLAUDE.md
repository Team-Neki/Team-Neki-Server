# CLAUDE.md

Instructions for Claude Code when working with this repository.

## Quick Reference

```bash
# Build & Run
./gradlew build                    # Build project
./gradlew :apps:api:bootRun        # Run API locally (requires Docker). 루트 bootRun 은 api/batch 를 둘 다 실행하므로 금지
./gradlew :apps:batch:bootRun --args="--spring.batch.job.name=searchIndexJob businessDate=2026-09-25"  # 배치 잡 1회 실행 후 종료
./gradlew :apps:batch:bootRun --args="--spring.batch.job.name=weekendExploreJob businessDate=2026-10-06"  # 알림 발송 잡 (weeklyReminderJob, weekendExploreJob, holidayExploreJob). 로컬은 Firebase 키 파일 필요
./gradlew test                     # Run all tests (api 테스트는 Testcontainers 로 postgis 를 띄우므로 Docker 필요)
./gradlew spotlessApply            # Format code (ktlint)

# Docker (local development)
docker compose up -d               # Start PostgreSQL + Redis
docker compose down                # Stop containers
```

---

## Project Overview

**Neki** is a photo booth platform API server providing:

- **Photo Poses**: Users share photo booth pose recommendations
- **Photo Archiving**: Store and organize photos in folders
- **Booth Location Search**: Map-based search across multiple photo booth brands

| Profile   | Infrastructure |
|-----------|----------------|
| `local`   | Docker Compose |
| `staging` | k3s (Linux)    |
| `prod`    | k3s (Linux)    |

---

## Technology Stack

| Category   | Technology                       |
|------------|----------------------------------|
| Language   | Kotlin 2.0, Java 21              |
| Framework  | Spring Boot 3.5                  |
| Database   | PostgreSQL (main), Redis (cache) |
| ORM        | JPA + QueryDSL                   |
| Auth       | JWT, OAuth (Kakao, Apple OIDC)   |
| Storage    | AWS S3                           |
| Docs       | SpringDoc OpenAPI (Swagger)      |
| Testing    | Kotest, MockK                    |
| Code Style | ktlint via Spotless              |

---

## Pre-Task Checklist (Mandatory)

Before starting any task, load the relevant skill (auto-loaded based on context, or invoke via slash
command):

| Task Type           | Skill (slash command) |
|---------------------|-----------------------|
| Writing tests       | `/testing`            |
| API development     | `/api-patterns`       |
| Architecture/Design | `/architecture`       |
| Configuration       | `/configuration`      |
| Logging/Metrics     | `/observability`      |
| S3 uploads/Media    | `/presigned-url-flow` |
| PR 리뷰 반영        | `/resolve-review`     |
| Committing changes  | `/commit`             |
| Committing + PR     | `/commit-push-pr` + `docs/conventions/pull-request.md` |

---

## Critical Constraints

### ❌ NEVER DO

| Constraint                            | Reason                                        |
|---------------------------------------|-----------------------------------------------|
| Import from other domains             | Breaks module isolation                       |
| Bypass domain interfaces to access infra | Violates Clean Architecture (exception: user) |
| Remove observability code             | Critical for production debugging             |

### ✅ ALWAYS DO

| Practice                                     | Reason                                                                                           |
|----------------------------------------------|--------------------------------------------------------------------------------------------------|
| Wrap responses in `BaseResponse`             | Consistent API format                                                                            |
| Use `BusinessException` for errors           | Centralized error handling                                                                       |
| Write E2E tests for new endpoints            | Quality assurance                                                                                |
| Follow existing package structure            | Maintainability                                                                                  |
| Run `spotlessApply` before commit            | Code style consistency                                                                           |
| Delete dependent entities first              | Prevents orphan records and FK violations                                                        |
| Add Flyway migration when changing DB schema | 컬럼 추가를 포함해 `@Column` length, type, constraint 변경 시 `modules/postgres/src/main/resources/db/migration/` 에 다음 버전의 SQL 파일 추가 필수 |
| 마이그레이션 PR은 앱 코드와 분리하고 머지 직후 Deploy Migration 실행 | staging·prod의 migrate는 `apps/migration` Job만 한다(`deploy-migration-{staging,prod}.yml`, 수동). api·admin·batch는 validate만 해서 미적용 마이그레이션이 있으면 새 파드가 뜨지 않는다. 순서: 마이그레이션 PR 머지 → Deploy Migration (staging → prod) → 그 스키마를 쓰는 앱 PR 머지·배포. 실행을 미루면 그사이 main에 머지된 다른 api 변경도 배포되지 않는다 |
| DB 컬럼명은 snake_case                        | `@Column(name = "support_android_qr")` 처럼 name을 명시. 카멜케이스 컬럼명 금지 (PR #313 리뷰)          |
| Soft delete는 `deleted_at` + `@SQLRestriction` | boolean 플래그 대신 `deleted_at TIMESTAMP NULL` 컬럼과 `@SQLRestriction("deleted_at IS NULL")` 사용. PhotoImage 참조 (PR #313 리뷰) |
| Soft delete 엔티티의 unique는 partial index    | 테이블 전체 unique는 삭제된 행이 값을 영구 점유. `CREATE UNIQUE INDEX ... WHERE deleted_at IS NULL`로 걸고 `@Column(unique = true)`는 제거 (PR #313 리뷰) |
| 조회 실패 예외는 Service 계층에서 던짐          | Repository 어댑터는 nullable 반환, 호출부 Service에서 `BusinessException(ResultCode.NOT_FOUND)` 던짐 (PR #313 리뷰) |
| 유니크 제약 컬럼은 저장/수정 전 중복 검사        | DB unique constraint에만 의존하지 말고 `existsBy...`로 검사 후 `BusinessException` 던짐 (PR #313 리뷰)  |

### DB/Entity 변경 체크리스트 (Mandatory)

엔티티나 스키마를 변경하면 커밋 전에 반드시 아래를 전부 점검한다:

1. **Flyway 마이그레이션**: 컬럼 추가/변경/제약 변경분이 다음 버전 SQL 파일로 추가됐는가
2. **컬럼명**: 전부 snake_case인가 (`@Column(name = ...)` 명시)
3. **기존 제약과의 충돌**: 기존 unique/FK/index가 새 동작(soft delete, `@SQLRestriction` 등)과 충돌하지 않는가. 기존 테이블 스키마는 `db/migration/`의 이전 마이그레이션에서 직접 확인
4. **애플리케이션 검사와 DB 제약의 기준 일치**: `existsBy...` 사전 검사가 보는 범위와 DB 제약이 보는 범위가 같은가 (`@SQLRestriction`은 derived query에도 적용됨)
5. **테스트 환경과의 정합성**: api 테스트는 Testcontainers(postgis) + Flyway 로 실제 스키마를 쓰지만, batch 테스트는 아직 H2 + `ddl-auto: create-drop` + Flyway 비활성이다. 실제 스키마(Flyway)와 다른 DDL을 만드는 엔티티 어노테이션(`unique = true` 등)이 없는가
6. **마이그레이션 PR 분리**: `db/migration` SQL 은 앱 코드와 별도 PR 로 올린다(`docs/` 와 테스트 seed `apps/*/src/test/resources/db/*test-migration/` 만 함께 넣을 수 있음). 마이그레이션 PR 머지 후 Deploy Migration 을 staging -> prod 순으로 돌린 뒤 앱 PR 을 머지한다. 앱 PR 은 마이그레이션 브랜치를 base 로 둔다. 마이그레이션 PR 이 squash 머지되면 앱 PR 을 main 으로 retarget 한 뒤 main 을 병합(또는 `git rebase --onto main <마이그레이션 브랜치>`, 브랜치를 지웠으면 마이그레이션 마지막 커밋 SHA)해 SQL 이 diff 에서 빠지게 한다. 이미 머지된 마이그레이션은 수정·삭제하지 않고 새 버전으로 고친다. CI `Migration PR Check` 가 검사한다

---

## Code Modification Guidelines

1. **Minimal changes**: Prefer targeted fixes over large refactors
2. **Follow conventions**: Match existing naming and package patterns
3. **No new dependencies**: Unless explicitly requested
4. **No reformatting**: Only modify relevant files
5. **Test coverage**: Add E2E tests for new endpoints

### Pull Request

PR 을 만들거나 PR 제목·본문을 고칠 때는 먼저 `docs/conventions/pull-request.md` 를 읽고 따른다.

### Variable Type Declaration Convention

- **Explicit type**: When assigning from method/function calls → `val result: Type = someMethod()`
- **Type inference**: For constructors, literals, collection builders, type conversions, property
  access
- Reference: `.claude/commands/add-types.md` for full rules

---

## Skills (Auto-loaded Context)

Skills are auto-loaded when relevant tasks are detected, or can be invoked manually:

| Skill                | Slash Command         | Auto-loads When                                   |
|----------------------|-----------------------|---------------------------------------------------|
| `api-patterns`       | `/api-patterns`       | API endpoint development, request/response design |
| `architecture`       | `/architecture`       | New domain/module design, Clean Architecture      |
| `commit`             | `/commit`             | 코드 작업 완료 후 커밋 생성                                  |
| `commit-push-pr`     | `/commit-push-pr`     | 커밋 + push + PR 생성 (PR 생성 시 반드시 사용)              |
| `configuration`      | `/configuration`      | Environment settings, profiles, secrets           |
| `observability`      | `/observability`      | Logging, metrics, monitoring                      |
| `presigned-url-flow` | `/presigned-url-flow` | S3 upload, media/image handling                   |
| `resolve-review`     | `/resolve-review`     | PR 코드 리뷰 피드백 반영 및 답글 작성 |
| `testing`            | `/testing`            | Writing tests, test coverage                      |

---

## Agents

특정 작업에 특화된 agent. `Agent` 툴 또는 슬래시 커맨드로 호출한다:

| Agent               | 역할                                      | src/main/ 수정 |
|---------------------|-------------------------------------------|---------------|
| `unit-test-writer`  | UseCase 단위 테스트 작성 (JUnit5 + MockK)  | ❌ 금지        |
| `e2e-test-writer`   | API E2E 테스트 작성                        | ❌ 금지        |
| `test-validator`    | 테스트 실패 원인 진단 리포트 (수정 없음)     | ❌ 불가        |
| `api-scaffold`      | API 엔드포인트 전체 스캐폴딩                | ✅ 가능        |
| `db-migration`      | Flyway 마이그레이션 SQL 생성               | ✅ 가능        |
| `pr-reviewer`       | PR 컨벤션 정적 리뷰 (수정 없음)             | ❌ 불가        |

**테스트 워크플로우:**
```
unit-test-writer / e2e-test-writer  →  테스트 작성
        ↓ 실패 시
test-validator  →  원인 진단 (TEST_ERROR / LOGIC_BUG / SPEC_MISMATCH)
        ↓
TEST_ERROR   → test-writer agent에 재위임
LOGIC_BUG    → 개발자가 Claude Code로 직접 수정
SPEC_MISMATCH → 요구사항 재확인
```

### Quick File Reference

| Component          | Location                                                         |
|--------------------|------------------------------------------------------------------|
| UseCase annotation | `core/src/main/kotlin/com/neki/common/annotation/UseCase.kt`          |
| Base response      | `core/src/main/kotlin/com/neki/common/api/dto/BaseResponse.kt`        |
| Result codes       | `core/src/main/kotlin/com/neki/common/code/ResultCode.kt`             |
| Business exception | `core/src/main/kotlin/com/neki/common/exception/BusinessException.kt` |
| E2E test base      | `apps/api/src/test/kotlin/com/neki/api/e2e/E2ETestBase.kt`                |
| 완료 판정 오라클    | `docs/oracle/<topic>.md` (auto 항목은 명령으로 재검증, manual 은 배포 후 확인) |
