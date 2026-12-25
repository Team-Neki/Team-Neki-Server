package com.neki.api.collaboration.api.controller

import com.neki.api.collaboration.api.dto.CollaborationConverter
import com.neki.api.collaboration.api.dto.CollaborationRequest
import com.neki.api.collaboration.api.dto.CollaborationResponse
import com.neki.api.collaboration.application.GetCollaborationBannersUseCase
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
 * description    : 콜라보 배너·목록(PLP)·필터·상세(PDP) API
 */
@RequiresSecurity
@Tag(name = "collaboration v1", description = "콜라보레이션 API")
@RestController
@RequestMapping("/api/v1/collaborations")
class CollaborationController(
    private val getCollaborationFilterUseCase: GetCollaborationFilterUseCase,
    private val getCollaborationsUseCase: GetCollaborationsUseCase,
    private val getCollaborationBannersUseCase: GetCollaborationBannersUseCase,
    private val getCollaborationDetailUseCase: GetCollaborationDetailUseCase,

    private val requestConverter: CollaborationConverter.RequestConverter,
    private val responseConverter: CollaborationConverter.ResponseConverter,
) {

    @Operation(
        summary = "콜라보 목록 필터 API",
        description = """
            콜라보 목록에서 쓸 브랜드·상태 칩을 조회합니다. filterGroup 은 목록 API 와 같습니다.

            * brandFilter 는 고른 브랜드를 뺀 나머지 filterGroup 에 맞는 콜라보가 1개 이상 있는 브랜드입니다. 순서는 지도 브랜드 필터와 같습니다
              홈 칩은 statuses 에 ONGOING, UPCOMING 을, 전체보기 브랜드 시트는 statusFilter 없이 보내면 됩니다
            * statusFilter 는 항상 ONGOING, UPCOMING, END 셋입니다
            * count 는 filterGroup 을 전부 적용한 현재 목록 안의 건수입니다. 브랜드를 고르면 고르지 않은 브랜드는 0 이 되지만 칩은 남습니다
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

        val response: CollaborationResponse.GetFilter = responseConverter.toGetFilterResponse(result)

        return BaseResponse(data = response)
    }

    @Operation(
        summary = "콜라보 목록 API",
        description = """
            filterGroup 을 적용한 콜라보 목록을 페이지 단위로 조회합니다. 키워드 검색은 아직 없습니다.

            * filterGroup 은 필수입니다. 필터를 안 걸려면 {} 를 보냅니다. 이때 종료된 콜라보도 나옵니다
            * 필터끼리는 AND, 한 필터 안의 값끼리는 OR 입니다. 포토이즘·하루필름 + 진행 중 = (포토이즘 OR 하루필름) AND 진행 중
            * brandFilter.brands, statusFilter.statuses 가 null 또는 [] 이면 그 필터를 걸지 않습니다
            * excludeCollaborationFilter 로 특정 콜라보를 뺍니다. 상세 화면 하단 목록에서 지금 콜라보를 뺄 때 씁니다
            * 정렬은 처음 수집된 날 최신순 → 오픈일 빠른 순(모르면 뒤) → 브랜드 이름순 → ID 순입니다. 상태로 묶지 않습니다
            * 상태는 시작일이 내일 이후면 UPCOMING, 종료일이 지났으면 END, 나머지는 ONGOING 입니다.
              종료일을 모르면 처음 수집한 날(시작일이 더 늦으면 시작일)부터 30일째까지 ONGOING 이고 endDate 는 null 입니다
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

        val response: CollaborationResponse.GetCollaborations = responseConverter.toGetCollaborationsResponse(result)

        return BaseResponse(data = response)
    }

    @Operation(
        summary = "콜라보 상단 배너 API",
        description = """
            콜라보 탭 상단 배너에 넣을 진행 중 콜라보를 순서대로 조회합니다. 항목은 목록 API 와 같습니다.

            * 최근 7일 안에 시작한 진행 중 콜라보 전부입니다. 시작일을 모르면 처음 수집한 날로 봅니다
            * 3개가 안 되면 나머지 진행 중 콜라보를 시작일 최신순으로 채워 3개까지 내려줍니다
            * 정렬은 시작일 최신순 → 게시일 최신순 → 종료일 빠른 순 → 브랜드 이름순입니다
            * 진행 중 콜라보가 없으면 빈 배열입니다. 오픈 예정으로 채우지 않습니다
            """,
    )
    @GetMapping("/banners")
    fun getCollaborationBanners(
        @AuthenticationPrincipal(expression = "id") userId: Long,
    ): BaseResponse<CollaborationResponse.GetBanners> {
        val result: CollaborationResult.GetBanners =
            getCollaborationBannersUseCase.execute(CollaborationQuery.GetBanners(userId))

        val response: CollaborationResponse.GetBanners = responseConverter.toGetBannersResponse(result)

        return BaseResponse(data = response)
    }

    @Operation(
        summary = "콜라보 상세 API",
        description = """
            콜라보 상세를 조회합니다. 없거나 관리자가 숨긴 ID 면 D-04 입니다. 종료된 콜라보도 조회됩니다.

            * collaborationImages 는 1장 이상이며 첫 장이 목록의 대표 이미지와 같습니다
            * startDate, endDate 는 모르면 null 입니다
            * sourceUrl 은 원문 링크(인스타그램·웹)입니다
            """,
    )
    @GetMapping("/{collaborationId}")
    fun getCollaborationDetail(
        @AuthenticationPrincipal(expression = "id") userId: Long,
        @PathVariable collaborationId: Long,
    ): BaseResponse<CollaborationResponse.GetCollaboration> {
        val result: CollaborationResult.GetCollaboration =
            getCollaborationDetailUseCase.execute(CollaborationQuery.GetCollaboration(userId, collaborationId))

        val response: CollaborationResponse.GetCollaboration = responseConverter.toGetCollaborationResponse(result)

        return BaseResponse(data = response)
    }
}
