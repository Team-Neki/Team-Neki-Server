package com.neki.api.collaboration.api.dto

import com.fasterxml.jackson.annotation.JsonInclude
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min

/**
 * fileName       : CollaborationRequest
 * author         : koo
 * date           : 2026. 12. 13. 오후 10:49
 * description    : 콜라보 목록·필터 요청 DTO
 */
object CollaborationRequest {

    @Schema(
        name = "CollaborationFilterRequest",
        description = "콜라보 목록에서 쓸 수 있는 필터 요청. filterGroup 은 목록 요청과 같습니다.",
        example = """
            {
                "filterGroup": {
                    "statusFilter": { "statuses": [{ "type": "ONGOING" }] }
                }
            }
        """,
    )
    data class GetFilter(
        @field:Schema(description = "필터 그룹. 필수이며 필터를 안 걸려면 {} 를 보냅니다")
        @field:Valid
        val filterGroup: FilterGroup,
    )

    @Schema(
        name = "CollaborationsRequest",
        description = "콜라보 목록 요청",
        example = """
            {
                "filterGroup": {
                    "brandFilter": { "brands": [{ "brandId": 1 }, { "brandId": 2 }] },
                    "statusFilter": { "statuses": [{ "type": "ONGOING" }, { "type": "UPCOMING" }] },
                    "sortFilter": { "type": "DEFAULT" }
                },
                "page": 0,
                "size": 20
            }
        """,
    )
    data class GetCollaborations(
        @field:Schema(description = "필터 그룹. 필수이며 필터를 안 걸려면 {} 를 보냅니다")
        @field:Valid
        val filterGroup: FilterGroup,

        @field:Schema(description = "페이지 번호. 0부터 시작", example = "0", defaultValue = "0")
        @field:Min(value = 0, message = "page는 0 이상이어야 합니다.")
        val page: Int = 0,

        @field:Schema(description = "페이지 크기. 1~100", example = "20", defaultValue = "20")
        @field:Min(value = 1, message = "size는 1 이상이어야 합니다.")
        @field:Max(value = 100, message = "size는 100 이하여야 합니다.")
        val size: Int = 20,
    )

    @Schema(
        name = "CollaborationFilterGroupRequest",
        description = "콜라보 목록·필터 공통 필터 그룹. 필터끼리는 AND, 한 필터 안의 값끼리는 OR 로 적용합니다",
    )
    data class FilterGroup(
        @field:Schema(description = "브랜드 필터. 없으면 모든 브랜드")
        @field:Valid
        val brandFilter: BrandFilter? = null,

        @field:Schema(description = "상태 필터. 없으면 모든 상태")
        @field:Valid
        val statusFilter: StatusFilter? = null,

        @field:Schema(description = "제외할 콜라보 필터. 상세 화면 하단의 다른 콜라보 목록에서 지금 콜라보를 뺄 때 씁니다")
        @field:Valid
        val exceptCollaborationFilter: ExceptCollaborationFilter? = null,

        @field:Schema(description = "정렬 필터. 현재 DEFAULT 뿐이며 진행 중 → 진행 예정 → 종료 순, 같은 상태면 시작일 최신 순")
        @field:Valid
        val sortFilter: SortFilter? = null,
    ) {
        @Schema(name = "CollaborationBrandFilterRequest")
        data class BrandFilter(
            @field:Schema(
                description = "브랜드 목록. 여러 개면 OR. null 또는 [] 이면 모든 브랜드",
                example = """[{"brandId": 1}, {"brandId": 2}]""",
            )
            val brands: List<Brand>? = null,
        ) {
            @Schema(name = "CollaborationBrandRequest")
            data class Brand(
                @field:Schema(description = "브랜드 ID", example = "1")
                val brandId: Long,
            )
        }

        @Schema(name = "CollaborationStatusFilterRequest")
        data class StatusFilter(
            @field:Schema(
                description = "상태 목록. 여러 개면 OR. null 또는 [] 이면 모든 상태",
                example = """[{"type": "ONGOING"}, {"type": "UPCOMING"}]""",
            )
            val statuses: List<Status>? = null,
        ) {
            @Schema(name = "CollaborationStatusRequest")
            data class Status(
                @field:Schema(description = "상태", example = "ONGOING")
                val type: CollaborationResponse.StatusType,
            )
        }

        @Schema(name = "CollaborationExceptCollaborationFilterRequest")
        data class ExceptCollaborationFilter(
            @field:Schema(
                description = "제외할 콜라보 목록. null 또는 [] 이면 제외 없음",
                example = """[{"collaborationId": 1}]""",
            )
            val collaborations: List<Collaboration>? = null,
        ) {
            @Schema(name = "CollaborationExceptRequest")
            data class Collaboration(
                @field:Schema(description = "콜라보 ID", example = "1")
                val collaborationId: Long,
            )
        }

        @Schema(name = "CollaborationSortFilterRequest")
        data class SortFilter(
            @field:Schema(description = "정렬 기준", example = "DEFAULT")
            val type: SortType = SortType.DEFAULT,

            @field:Schema(description = "정렬 방향. 지정하지 않으면 필드를 생략합니다", example = "ASC")
            @field:JsonInclude(JsonInclude.Include.NON_NULL)
            val order: Order? = null,
        ) {
            enum class SortType {
                DEFAULT,
            }

            enum class Order {
                ASC,
                DESC,
            }
        }
    }
}
