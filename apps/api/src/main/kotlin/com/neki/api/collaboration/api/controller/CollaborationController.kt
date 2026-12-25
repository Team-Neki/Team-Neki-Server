package com.neki.api.collaboration.api.controller

import com.neki.api.collaboration.api.dto.CollaborationConverter
import com.neki.api.collaboration.api.dto.CollaborationRequest
import com.neki.api.collaboration.api.dto.CollaborationResponse
import com.neki.api.collaboration.application.GetCollaborationDetailUseCase
import com.neki.api.collaboration.application.GetCollaborationFilterUseCase
import com.neki.api.collaboration.application.GetCollaborationsUseCase
import com.neki.api.collaboration.application.dto.CollaborationResult
import com.neki.api.common.api.document.RequiresSecurity
import com.neki.core.api.dto.BaseResponse
import com.neki.domain.collaboration.dto.CollaborationQuery
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * fileName       : CollaborationController
 * author         : koo
 * date           : 2026. 12. 13. 오후 10:47
 * description    : 콜라보 목록(PLP)·필터·상세(PDP) API. Workflow 가 반영한 TB_COLLABORATION 을 읽는다
 */
@RequiresSecurity
@Tag(name = "collaboration v1", description = "콜라보레이션 API")
@RestController
@RequestMapping("/api/v1/collaborations")
class CollaborationController(
    private val getCollaborationFilterUseCase: GetCollaborationFilterUseCase,
    private val getCollaborationsUseCase: GetCollaborationsUseCase,
    private val getCollaborationDetailUseCase: GetCollaborationDetailUseCase,
    private val requestConverter: CollaborationConverter.RequestConverter,
    private val responseConverter: CollaborationConverter.ResponseConverter,
) {

    @Operation(
        summary = "콜라보 목록 필터 API",
        description = """
            콜라보 목록에서 쓸 브랜드·상태 칩을 조회합니다. filterGroup 은 목록 API 와 같습니다.

            count 는 filterGroup 을 전부 적용한 현재 목록 안에서 그 값을 가진 콜라보 수입니다.
            칩마다 셀 때 자기 필터도 적용하므로, 브랜드를 고르면 고르지 않은 브랜드는 0 이 됩니다.

            * 칩은 0건이어도 숨기지 않습니다. brandFilter 는 브랜드 전체 조회에 나오는 모든 브랜드(브랜드 ID 순),
              statusFilter 는 항상 ONGOING, UPCOMING, END 셋입니다
            * 고른 칩들의 count 합은 목록 API 의 전체 건수와 같습니다
            * sortFilter 는 집계에 영향이 없습니다
            * 브랜드 이미지는 내려주지 않습니다. 브랜드 전체 조회의 값을 id 로 매칭해 재사용하세요
            """,
    )
    @PostMapping("/filter")
    fun getCollaborationFilter(
        @AuthenticationPrincipal(expression = "id") userId: Long,
        @Valid @RequestBody request: CollaborationRequest.GetFilter,
    ): BaseResponse<CollaborationResponse.GetFilter> {
        val query: CollaborationQuery.GetFilter = requestConverter.toGetFilterQuery(userId, request)
        val result: CollaborationResult.GetFilter = getCollaborationFilterUseCase.execute(query)

        return BaseResponse(data = responseConverter.toGetFilterResponse(result))
    }

    @Operation(
        summary = "콜라보 목록 API",
        description = """
            filterGroup 을 적용한 콜라보 목록을 페이지 단위로 조회합니다. 키워드 검색은 아직 없습니다.

            * filterGroup 은 필수입니다. 필터를 안 걸려면 {} 를 보냅니다
            * 필터끼리는 AND, 한 필터 안의 값끼리는 OR 입니다. 포토이즘·하루필름 + 진행 중 = (포토이즘 OR 하루필름) AND 진행 중
            * brandFilter.brands, statusFilter.statuses 가 null 또는 [] 이면 그 필터를 걸지 않습니다
            * excludeCollaborationFilter 로 특정 콜라보를 뺍니다. 상세 화면 하단 목록에서 지금 콜라보를 뺄 때 씁니다
            * 상태는 운영 기간과 오늘(KST)로 정합니다. 시작일 전이면 진행 예정, 종료일이 지났으면 종료, 그 밖은 진행 중입니다
            * 정렬은 진행 중 → 진행 예정 → 종료 순, 같은 상태면 시작일 최신 순입니다
            * 시작일을 모르면 상태·NEW·정렬은 원문 게시일(없으면 수집일)을 시작일로 보고 정하며, startDate 는 null 로 내려줍니다
            * page, size 는 body 로 받습니다. page 는 0부터(기본 0), size 는 1~100(기본 20) 이고 범위를 벗어나면 D-01 입니다.
              마지막 페이지면 hasNext 가 false 입니다
            * 결과가 없으면 빈 배열입니다. D-04 가 아닙니다
            """,
    )
    @PostMapping
    fun getCollaborations(
        @AuthenticationPrincipal(expression = "id") userId: Long,
        @Valid @RequestBody request: CollaborationRequest.GetCollaborations,
    ): BaseResponse<CollaborationResponse.GetCollaborations> {
        val query: CollaborationQuery.GetCollaborations = requestConverter.toGetCollaborationsQuery(userId, request)
        val result: CollaborationResult.GetCollaborations = getCollaborationsUseCase.execute(query)

        return BaseResponse(data = responseConverter.toGetCollaborationsResponse(result))
    }

    @Operation(
        summary = "콜라보 상세 API",
        description = """
            콜라보 상세를 조회합니다. 없거나 숨긴 콜라보면 D-04 입니다.

            * collaborationImages 는 1장 이상이며 첫 장이 목록의 대표 이미지와 같습니다
            * startDate, endDate 는 모르면 null 입니다
            * startDate 는 시작일 0시, endDate 는 종료일 23:59:59 입니다
            * sourceUrl 은 원문 링크(인스타그램·웹)입니다
            """,
    )
    @GetMapping("/{collaborationId}")
    fun getCollaborationDetail(
        @AuthenticationPrincipal(expression = "id") userId: Long,
        @PathVariable collaborationId: Long,
    ): BaseResponse<CollaborationResponse.GetCollaboration> {
        val query: CollaborationQuery.GetCollaboration = requestConverter.toGetCollaborationQuery(
            userId,
            collaborationId,
        )
        val result: CollaborationResult.Collaboration = getCollaborationDetailUseCase.execute(query)

        return BaseResponse(data = responseConverter.toGetCollaborationResponse(result))
    }
}
