package com.neki.admin.map.api

import com.neki.admin.map.application.AdminManualPhotoBoothFacade
import com.neki.core.api.dto.BaseResponse
import com.neki.domain.map.dto.ManualPhotoBoothCommand
import io.swagger.v3.oas.annotations.Operation
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * 수집 경로에 없는 지점을 관리자가 직접 등록한다 (TB_PHOTO_BOOTH_MANUAL).
 * 지도·검색에는 다음 Workflow enrich 실행 뒤에 반영되며 저장 즉시 보이지 않는다.
 */
@RestController
@RequestMapping("/admin/photo-booth/manual")
class ManualPhotoBoothAdminController(private val facade: AdminManualPhotoBoothFacade) {

    @Operation(
        summary = "수동 등록 지점 목록",
        description = """
            최근 등록순. brandId 를 넘기면 해당 브랜드만 조회한다.
            reflectedOnMap 은 마지막 Workflow enrich 가 이 지점의 마지막 수정 내용을 실었고, 브랜드가 지도 노출이며 좌표가 있어 지금 지도에 그대로 나오는지다. 수정 뒤 다음 enrich 전이면 false 다.
        """,
    )
    @GetMapping
    fun getManualPhotoBooths(
        @Valid request: ManualPhotoBoothAdminDto.Request.GetManualPhotoBooths,
    ): BaseResponse<ManualPhotoBoothAdminDto.Response.GetManualPhotoBooths> =
        BaseResponse(data = facade.getManualPhotoBooths(request.toQuery()))

    @Operation(
        summary = "수동 등록 지점 단건 조회",
        description = """
            목록 항목과 같은 모양이다. reflectedOnMap 의 뜻은 목록과 같다.
            없거나 삭제된 지점이면 400 D-04 이다.
        """,
    )
    @GetMapping("/{manualPhotoBoothId}")
    fun getManualPhotoBooth(
        @PathVariable manualPhotoBoothId: Long,
    ): BaseResponse<ManualPhotoBoothAdminDto.Response.GetManualPhotoBooths.Item> =
        BaseResponse(data = facade.getManualPhotoBooth(manualPhotoBoothId))

    @Operation(
        summary = "수동 지점 등록",
        description = """
            지도·검색 반영은 저장 즉시가 아니라 다음 Workflow enrich 실행 뒤다.
            삭제됐거나 없는 brandId 면 400 D-04, 좌표가 한국 범위(경도 124.5~132.0, 위도 33.0~38.6) 밖이면 400 D-01 이다.
        """,
    )
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping
    fun addManualPhotoBooth(
        @RequestBody @Valid request: ManualPhotoBoothAdminDto.Request.AddManualPhotoBooth,
    ): BaseResponse<Any> {
        facade.addManualPhotoBooth(request.toCommand())
        return BaseResponse(data = null)
    }

    @Operation(
        summary = "수동 지점 부분 수정",
        description = """
            넘긴 필드만 바꾼다. 하나도 넘기지 않거나 경도·위도 중 하나만 넘기면 400 이다. phone 은 ""(빈 문자열)로 지운다.
            브랜드는 원천 키(tb_brand.code, manual-<id>)의 일부라 바꿀 수 없으므로 삭제 후 다시 등록한다.
        """,
    )
    @PatchMapping("/{manualPhotoBoothId}")
    fun updateManualPhotoBooth(
        @PathVariable manualPhotoBoothId: Long,
        @RequestBody @Valid request: ManualPhotoBoothAdminDto.Request.UpdateManualPhotoBooth,
    ): BaseResponse<Any> {
        facade.updateManualPhotoBooth(request.toCommand(manualPhotoBoothId))
        return BaseResponse(data = null)
    }

    @Operation(summary = "수동 지점 삭제", description = "soft delete. 다음 enrich 실행부터 지도·검색에서 빠진다.")
    @DeleteMapping("/{manualPhotoBoothId}")
    fun deleteManualPhotoBooth(@PathVariable manualPhotoBoothId: Long): BaseResponse<Any> {
        facade.deleteManualPhotoBooth(ManualPhotoBoothCommand.DeleteManualPhotoBooth(manualPhotoBoothId))
        return BaseResponse(data = null)
    }
}
