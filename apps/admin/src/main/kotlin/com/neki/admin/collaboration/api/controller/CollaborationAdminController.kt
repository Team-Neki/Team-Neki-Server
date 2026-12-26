package com.neki.admin.collaboration.api.controller

import com.neki.admin.collaboration.api.dto.CollaborationAdminDto
import com.neki.admin.collaboration.application.AdminCollaborationFacade
import com.neki.core.api.dto.BaseResponse
import io.swagger.v3.oas.annotations.Operation
import jakarta.validation.Valid
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * Workflow 가 매일 수집해 반영하는 콜라보(브랜드 소식)를 확인하고 고친다. 고친 값은 다음 수집이 덮지 않는다.
 */
@RestController
@RequestMapping("/admin/collaboration")
class CollaborationAdminController(private val facade: AdminCollaborationFacade) {

    @Operation(
        summary = "콜라보 목록",
        description = """
            숨긴 콜라보도 나온다. 원문 게시일 최신순이고 게시일을 모르면 뒤에 온다.
            brandId·hidden·status·keyword(제목·본문 부분일치, 대소문자 무시)는 넘기지 않으면 거르지 않는다.
            brands 는 brandId 를 뺀 나머지 조건에 맞는 콜라보가 있는 브랜드와 건수다. 페이지와 무관하고 브랜드 이름순이다.
            title·startDate·endDate·status 는 앱에 보이는 값이다(관리자 값이 있으면 그 값, 없으면 수집한 값).
            title 이 null 이면 앱은 브랜드 이름을 제목으로 보여준다.
        """,
    )
    @GetMapping
    fun getCollaborations(
        @Valid request: CollaborationAdminDto.Request.GetCollaborations,
    ): BaseResponse<CollaborationAdminDto.Response.GetCollaborations> =
        BaseResponse(data = facade.getCollaborations(request.toQuery()))

    @Operation(
        summary = "콜라보 상세",
        description = "수집한 값(collected)과 관리자가 고친 값(admin)을 나눠 내려준다. 없으면 400 D-04 다.",
    )
    @GetMapping("/{collaborationId}")
    fun getCollaboration(
        @PathVariable collaborationId: Long,
    ): BaseResponse<CollaborationAdminDto.Response.GetCollaboration> =
        BaseResponse(data = facade.getCollaboration(collaborationId))

    @Operation(
        summary = "콜라보 관리자 값 저장",
        description = """
            관리자 값 전체를 보낸 내용으로 바꾼다(부분 수정이 아니다). 응답은 상세와 같다.
            title·excerpt 가 null 이거나 비어 있으면 수집한 값으로 돌아간다.
            period 가 null 이면 수집한 기간으로 돌아가고, 보내면 startDate·endDate 를 null 까지 그대로 쓴다. endDate 가 null 이면 끝나지 않는 상시다.
            시작일이 종료일보다 늦으면 400 D-01, 없는 콜라보면 400 D-04 다.
        """,
    )
    @PutMapping("/{collaborationId}")
    fun overrideCollaboration(
        @AuthenticationPrincipal(expression = "userId") adminId: Long,
        @PathVariable collaborationId: Long,
        @RequestBody @Valid request: CollaborationAdminDto.Request.OverrideCollaboration,
    ): BaseResponse<CollaborationAdminDto.Response.GetCollaboration> =
        BaseResponse(data = facade.overrideCollaboration(request.toCommand(collaborationId), adminId))
}
