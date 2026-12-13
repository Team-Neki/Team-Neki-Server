package com.neki.api.collaboration.api.controller

import com.neki.api.collaboration.api.dto.CollaborationRequest
import com.neki.api.collaboration.api.dto.CollaborationResponse
import com.neki.api.collaboration.application.GetCollaborationDetailUseCase
import com.neki.api.collaboration.application.GetCollaborationFilterUseCase
import com.neki.api.collaboration.application.GetCollaborationsUseCase
import com.neki.api.common.api.document.RequiresSecurity
import com.neki.core.api.dto.BaseResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * fileName       : CollaborationController
 * author         : koo
 * date           : 2026. 12. 13. 오후 10:47
 * description    : 콜라보 목록(PLP)·필터·상세(PDP) API. 지금은 mock 데이터를 반환한다
 */
@RequiresSecurity
@Tag(name = "collaboration v1", description = "콜라보레이션 API (mock)")
@RestController
@RequestMapping("/api/v1/collaborations")
class CollaborationController(
    private val getCollaborationFilterUseCase: GetCollaborationFilterUseCase,
    private val getCollaborationsUseCase: GetCollaborationsUseCase,
    private val getCollaborationDetailUseCase: GetCollaborationDetailUseCase,
) {

    @Operation(
        summary = "콜라보 목록 필터 API (mock)",
        description = """
            콜라보 목록에서 쓸 브랜드·상태 칩을 조회합니다. filterGroup 은 목록 API 와 같습니다.

            * brandFilter 는 filterGroup 의 다른 필터(상태·제외 콜라보)를 적용한 목록에 실제로 있는 브랜드만, 브랜드 ID 순입니다
            * count 는 그 브랜드의 콜라보 수입니다. brandFilter.brands 를 주면 그 브랜드만 집계합니다
            * statusFilter 는 항상 ONGOING, UPCOMING, END 셋입니다
            * 브랜드 이미지는 내려주지 않습니다. 브랜드 전체 조회의 값을 id 로 매칭해 재사용하세요
            """,
    )
    @PostMapping("/filter")
    fun getCollaborationFilter(
        @Valid @RequestBody request: CollaborationRequest.GetFilter,
    ): BaseResponse<CollaborationResponse.GetFilter> {
        val response: CollaborationResponse.GetFilter = getCollaborationFilterUseCase.execute(request.filterGroup)

        return BaseResponse(data = response)
    }

    @Operation(
        summary = "콜라보 목록 API (mock)",
        description = """
            filterGroup 을 적용한 콜라보 목록을 페이지 단위로 조회합니다. 키워드 검색은 아직 없습니다.

            * filterGroup 은 필수입니다. 필터를 안 걸려면 {} 를 보냅니다
            * brandFilter.brands 가 null 또는 [] 이면 모든 브랜드, statusFilter 가 없으면 모든 상태입니다
            * exceptCollaborationFilter 로 특정 콜라보를 뺍니다. 상세 화면 하단 목록에서 지금 콜라보를 뺄 때 씁니다
            * 정렬은 진행 중 → 진행 예정 → 종료 순, 같은 상태면 시작일 최신 순입니다
            * page 는 0부터, size 는 1~100 입니다. 마지막 페이지면 hasNext 가 false 입니다
            * 결과가 없으면 빈 배열입니다. D-04 가 아닙니다
            """,
    )
    @PostMapping
    fun getCollaborations(
        @Valid @RequestBody request: CollaborationRequest.GetCollaborations,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): BaseResponse<CollaborationResponse.GetCollaborations> {
        val response: CollaborationResponse.GetCollaborations =
            getCollaborationsUseCase.execute(request.filterGroup, page, size)

        return BaseResponse(data = response)
    }

    @Operation(
        summary = "콜라보 상세 API (mock)",
        description = """
            콜라보 상세를 조회합니다. 없는 ID 면 D-04 입니다.

            * collaborationImages 는 1장 이상이며 첫 장이 목록의 대표 이미지와 같습니다
            * startDate, endDate 는 모르면 null 입니다
            * sourceUrl 은 원문 링크(인스타그램·웹)이고 없으면 null 입니다
            """,
    )
    @GetMapping("/{collaborationId}")
    fun getCollaborationDetail(
        @PathVariable collaborationId: Long,
    ): BaseResponse<CollaborationResponse.GetCollaboration> {
        val response: CollaborationResponse.GetCollaboration = getCollaborationDetailUseCase.execute(collaborationId)

        return BaseResponse(data = response)
    }
}
