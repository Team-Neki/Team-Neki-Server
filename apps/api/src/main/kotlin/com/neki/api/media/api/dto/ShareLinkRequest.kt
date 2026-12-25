package com.neki.api.media.api.dto

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

/**
 * fileName       : ShareLinkRequest
 * author         : darren
 * date           : 2026. 11. 26.
 * description    : 공유 링크 관련 요청 DTO
 */
object ShareLinkRequest {
    @Schema(name = "IssueShareLinkRequest")
    data class IssueShareLink(
        @field:Schema(
            description = "공유할 사진의 스토리지 키 (사진 목록·상세 응답의 storageKey)",
            example = "photo-booth/0f8c2a4e-1b7d-4c39-9a51-2d6e8f3b7c10.jpg",
        )
        @field:NotBlank(message = "storageKey는 필수 입력값입니다.")
        @field:Size(max = 255, message = "storageKey는 255자 이하여야 합니다.")
        val storageKey: String?,
    )
}
