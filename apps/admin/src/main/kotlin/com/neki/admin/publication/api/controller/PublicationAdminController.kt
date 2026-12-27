package com.neki.admin.publication.api.controller

import com.neki.admin.publication.api.dto.PublicationAdminConverter
import com.neki.admin.publication.api.dto.PublicationAdminDto
import com.neki.admin.publication.application.AdminPublicationFacade
import com.neki.core.api.dto.BaseResponse
import com.neki.domain.publication.dto.PublicationCommand
import io.swagger.v3.oas.annotations.Operation
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * 기능별 버전 발행. {feature} 는 기능 이름 소문자(지금은 dictionary 뿐)이고 모르는 기능이면 400 D-01 이다.
 * 버전은 만들 때의 본문을 그대로 담는 불변 스냅샷이고, 활성 버전은 업로드에 성공한 발행만 바꾼다.
 * S3 업로드와 스케줄 실행은 Prefect 가 띄우는 batch 잡이 한다. 여기서는 발행 실행을 요청만 한다.
 */
@RestController
@RequestMapping("/admin/publications/{feature}")
class PublicationAdminController(private val facade: AdminPublicationFacade) {

    @Operation(summary = "발행 설정과 활성 버전")
    @GetMapping
    fun getPublication(@PathVariable feature: String): BaseResponse<PublicationAdminDto.Response.PublicationInfo> =
        BaseResponse(
            data = PublicationAdminConverter.toResponse(
                facade.getPublication(PublicationAdminConverter.toFeature(feature)),
            ),
        )

    @Operation(
        summary = "발행 설정 변경",
        description = """
            넘긴 값만 바꾼다. prefix 를 바꿔도 바로 올리지 않고 다음 발행이나 스케줄 실행이 새 prefix 에 쓴다.
            스케줄 실행은 Prefect 가 2시간마다 돌리므로 주기는 120분 단위로 올림된다(120분 이하는 모두 120분처럼 동작).
        """,
    )
    @PatchMapping
    fun updateSettings(
        @PathVariable feature: String,
        @RequestBody request: PublicationAdminDto.Request.UpdateSettings,
    ): BaseResponse<PublicationAdminDto.Response.PublicationInfo> = BaseResponse(
        data = PublicationAdminConverter.toResponse(
            facade.updateSettings(
                PublicationAdminConverter.toCommand(PublicationAdminConverter.toFeature(feature), request),
            ),
        ),
    )

    @Operation(summary = "버전 목록", description = "버전 번호 내림차순.")
    @GetMapping("/versions")
    fun getVersions(
        @PathVariable feature: String,
        @Valid request: PublicationAdminDto.Request.GetPage,
    ): BaseResponse<PublicationAdminDto.Response.GetVersions> = BaseResponse(
        data = PublicationAdminConverter.toResponse(
            facade.getVersions(
                PublicationAdminConverter.toVersionsQuery(PublicationAdminConverter.toFeature(feature), request),
            ),
        ),
    )

    @Operation(summary = "버전 만들기", description = "지금 내용 전체를 새 버전(최대 번호 + 1)으로 저장한다. 업로드는 하지 않는다.")
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping("/versions")
    fun createVersion(
        @AuthenticationPrincipal(expression = "userId") adminId: Long,
        @PathVariable feature: String,
        @RequestBody(required = false) request: PublicationAdminDto.Request.CreateVersion?,
    ): BaseResponse<PublicationAdminDto.Response.VersionInfo> = BaseResponse(
        data = PublicationAdminConverter.toResponse(
            facade.createVersion(
                PublicationAdminConverter.toCommand(PublicationAdminConverter.toFeature(feature), adminId, request),
            ),
        ),
    )

    @Operation(
        summary = "버전 발행 요청",
        description = """
            Prefect 에 발행 실행을 요청하고 기다리지 않는다(202). 실행은 버전 본문을 {s3Prefix}/versions/{version}/<feature>.json 에
            올리고, 성공한 뒤에만 활성 버전으로 바꾼다. 활성 버전보다 낮은 버전이면 ROLLBACK, 그 밖은 PUBLISH 이력을 남기고,
            업로드에 실패하면 FAILURE 이력을 남기며 활성 버전은 그대로다. 결과는 발행 이력과 활성 버전으로 확인한다.
            없는 버전이면 400 NOT_FOUND, Prefect 에 요청하지 못하면 503 D-24 다.
        """,
    )
    @ResponseStatus(HttpStatus.ACCEPTED)
    @PostMapping("/versions/{version}/publish")
    fun publish(
        @AuthenticationPrincipal(expression = "userId") adminId: Long,
        @PathVariable feature: String,
        @PathVariable version: Int,
    ): BaseResponse<PublicationAdminDto.Response.PublishRequested> = BaseResponse(
        data = PublicationAdminConverter.toResponse(
            facade.publish(PublicationCommand.Publish(PublicationAdminConverter.toFeature(feature), version, adminId)),
        ),
    )

    @Operation(summary = "발행 이력", description = "최신순. 발행·롤백·스케줄 재업로드의 성공과 실패를 모두 담는다. 요청만 하고 아직 끝나지 않은 실행은 없다.")
    @GetMapping("/history")
    fun getHistory(
        @PathVariable feature: String,
        @Valid request: PublicationAdminDto.Request.GetPage,
    ): BaseResponse<PublicationAdminDto.Response.GetHistory> = BaseResponse(
        data = PublicationAdminConverter.toResponse(
            facade.getHistory(
                PublicationAdminConverter.toHistoryQuery(PublicationAdminConverter.toFeature(feature), request),
            ),
        ),
    )
}
