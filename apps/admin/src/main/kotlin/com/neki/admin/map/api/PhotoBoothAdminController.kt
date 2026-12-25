package com.neki.admin.map.api

import com.neki.admin.map.application.AdminPhotoBoothFacade
import com.neki.core.api.dto.BaseResponse
import io.swagger.v3.oas.annotations.Operation
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * 지도·검색이 쓰는 전체 포토부스(tb_photo_booth_enriched) 조회. Workflow 소유 테이블이라 읽기만 한다.
 */
@RestController
@RequestMapping("/admin/photo-booth")
class PhotoBoothAdminController(private val facade: AdminPhotoBoothFacade) {

    @Operation(
        summary = "전체 부스 목록",
        description = """
            읽기 전용. 마지막 Workflow enrich 실행 결과(tb_photo_booth_enriched)라 수동 등록·수정은 다음 실행 뒤에 반영된다.
            지도 노출 여부와 관계없이 전부 보여주며 exposedOnMap 은 브랜드의 지도 노출 설정이다. 살아있는 브랜드가 없으면 브랜드 필드는 null 이다.
            brandId·keyword(지점명 부분일치, 대소문자 무시)·sourceType(COLLECTED, MANUAL)은 넘기지 않으면 거르지 않는다. 지점명·platform·idx 순이다.
        """,
    )
    @GetMapping
    fun getPhotoBooths(
        @Valid request: PhotoBoothAdminDto.Request.GetPhotoBooths,
    ): BaseResponse<PhotoBoothAdminDto.Response.GetPhotoBooths> =
        BaseResponse(data = facade.getPhotoBooths(request.toQuery()))
}
