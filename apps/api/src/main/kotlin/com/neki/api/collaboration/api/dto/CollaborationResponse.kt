package com.neki.api.collaboration.api.dto

import com.neki.domain.collaboration.models.CollaborationSourceType
import com.neki.domain.collaboration.models.CollaborationStatus
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDateTime

/**
 * fileName       : CollaborationResponse
 * author         : koo
 * date           : 2026. 12. 13. 오후 10:49
 * description    : 콜라보 목록·필터·상세 응답 DTO
 */
object CollaborationResponse {

    @Schema(name = "CollaborationFilterResponse")
    data class GetFilter(val brandFilter: List<BrandFilter>, val statusFilter: List<StatusFilter>) {
        @Schema(name = "CollaborationBrandFilterInfo")
        data class BrandFilter(
            @field:Schema(description = "브랜드 ID", example = "1")
            val id: Long,
            @field:Schema(description = "브랜드 이름", example = "포토이즘")
            val name: String,
            @field:Schema(description = "filterGroup 을 전부 적용한 현재 목록 안의 해당 브랜드 콜라보 수. 0 일 수 있음", example = "3")
            val count: Int,
        )

        @Schema(name = "CollaborationStatusFilterInfo")
        data class StatusFilter(
            @field:Schema(description = "상태", example = "ONGOING")
            val type: CollaborationStatus,
            @field:Schema(description = "filterGroup 을 전부 적용한 현재 목록 안의 해당 상태 콜라보 수. 0 일 수 있음", example = "5")
            val count: Int,
        )
    }

    @Schema(name = "CollaborationsResponse")
    data class GetCollaborations(
        val collaborations: List<Collaboration>,
        @field:Schema(description = "다음 페이지 존재 여부", example = "true")
        val hasNext: Boolean,
    ) {
        @Schema(name = "CollaborationInfo")
        data class Collaboration(
            @field:Schema(description = "콜라보 ID", example = "1")
            val collaborationId: Long,
            @field:Schema(description = "대표 이미지 URL")
            val collaborationImageUrl: String,
            @field:Schema(description = "콜라보 이름", example = "겨울 눈사람 한정 프레임")
            val collaborationName: String,
            @field:Schema(description = "브랜드 ID", example = "1")
            val brandId: Long,
            @field:Schema(description = "브랜드 이름", example = "포토이즘")
            val brandName: String,
            @field:Schema(
                description = "브랜드 로고 URL. 브랜드 전체 조회와 같은 /file/image 경로이며 로고가 없으면 null",
                example = "https://dev-yapp.suitestudy.com:4641/file/image/logo/PHOTOISM_LOGO_v2.png",
            )
            val brandImageUrl: String?,
            @field:Schema(description = "상태", example = "ONGOING")
            val status: CollaborationStatus,
            @field:Schema(description = "시작 일시. 모르면 null 이고 진행 중으로 봅니다")
            val startDate: LocalDateTime?,
            @field:Schema(description = "종료 일시. 모르면 null 이고 화면에는 미정으로 표시합니다")
            val endDate: LocalDateTime?,
            @field:Schema(description = "새 콜라보 여부(앱에 처음 노출된 날부터 3일)", example = "true")
            val isNew: Boolean,
        )
    }

    @Schema(name = "CollaborationBannersResponse")
    data class GetBanners(val collaborations: List<GetCollaborations.Collaboration>)

    @Schema(name = "CollaborationDetailResponse")
    data class GetCollaboration(
        val collaborationId: Long,
        val collaborationImages: List<Image>,
        val collaborationName: String,

        val brandId: Long,
        @field:Schema(
            description = "브랜드 로고 URL. 브랜드 전체 조회와 같은 /file/image 경로이며 로고가 없으면 null",
            example = "https://dev-yapp.suitestudy.com:4641/file/image/logo/PHOTOISM_LOGO_v2.png",
        )
        val brandImageUrl: String?,
        val brandName: String,

        val status: CollaborationStatus,
        val startDate: LocalDateTime?,
        val endDate: LocalDateTime?,

        val isNew: Boolean,
        val description: String?,

        @field:Schema(description = "원문 링크. 없으면 null")
        val sourceUrl: String?,
        val sourceType: CollaborationSourceType?,
    ) {
        @Schema(name = "CollaborationImageInfo")
        data class Image(val imageUrl: String)
    }
}
