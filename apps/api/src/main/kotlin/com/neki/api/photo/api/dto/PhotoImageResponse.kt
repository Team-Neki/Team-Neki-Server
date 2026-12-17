package com.neki.api.photo.api.dto

import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDateTime

/**
 * fileName       : PhotoImageResponse
 * author         : koo
 * date           : 2026. 7. 21.
 * description    : Photo image 관련 응답 DTO
 */
object PhotoImageResponse {
    @Schema(name = "GetPhotosResponse")
    data class GetPhotos(
        @field:Schema(description = "전체 개수")
        val totalCount: Long,
        @field:Schema(description = "사진 목록")
        val items: List<Item>,
        @field:Schema(description = "다음 페이지 존재 여부", example = "true")
        val hasNext: Boolean,
    ) {
        @Schema(name = "PhotoInfo")
        data class Item(
            @field:Schema(description = "사진 ID", example = "1")
            val photoId: Long,
            @field:Schema(
                description = "스토리지 키. 공유 링크 발급(POST /api/media/shares)에 보냅니다",
                example = "photo-booth/0f8c2a4e-1b7d-4c39-9a51-2d6e8f3b7c10.jpg",
            )
            val storageKey: String,
            @field:Schema(description = "사진 URL", example = "https://dev-yapp.suitestudy.com:4641/file/image/...")
            val imageUrl: String,
            @field:Schema(description = "즐겨찾기 여부", example = "true")
            val favorite: Boolean,
            @field:Schema(description = "파일 형식", example = "image/jpeg")
            val contentType: String,
            @field:Schema(description = "이미지 너비", example = "1080", nullable = true)
            val width: Int? = null,
            @field:Schema(description = "이미지 높이", example = "1440", nullable = true)
            val height: Int? = null,
            @field:Schema(description = "메모", example = "친구들이랑 함께", nullable = true)
            val memo: String? = null,
            @field:Schema(description = "업로드 날짜", example = "2025-12-23T07:09:00")
            val createdAt: LocalDateTime,
        )
    }

    @Schema(name = "GetPhotoResponse")
    data class GetPhoto(
        @field:Schema(description = "사진 ID", example = "1")
        val photoId: Long,
        @field:Schema(
            description = "스토리지 키. 공유 링크 발급(POST /api/media/shares)에 보냅니다",
            example = "photo-booth/0f8c2a4e-1b7d-4c39-9a51-2d6e8f3b7c10.jpg",
        )
        val storageKey: String,
        @field:Schema(description = "사진 URL", example = "https://dev-yapp.suitestudy.com:4641/file/image/...")
        val imageUrl: String,
        @field:Schema(description = "즐겨찾기 여부", example = "true")
        val favorite: Boolean,
        @field:Schema(description = "파일 형식", example = "image/jpeg")
        val contentType: String,
        @field:Schema(description = "이미지 너비", example = "1080", nullable = true)
        val width: Int? = null,
        @field:Schema(description = "이미지 높이", example = "1440", nullable = true)
        val height: Int? = null,
        @field:Schema(description = "메모", example = "친구들이랑 함께", nullable = true)
        val memo: String? = null,
        @field:Schema(description = "업로드 날짜", example = "2025-12-23T07:09:00")
        val createdAt: LocalDateTime,
        @field:Schema(
            description = "사진 찍은 날짜. PUT /api/photos/{photoId} 로 갱신할 때 이 값을 그대로 보내야 유지됩니다.",
            example = "2025-12-23T07:09:00",
            nullable = true,
        )
        val capturedAt: LocalDateTime? = null,
    )

    @Schema(name = "GetFavoriteSummaryResponse")
    data class GetFavoriteSummary(
        @field:Schema(
            description = "가장 최근 즐겨찾기 사진 URL",
            example = "https://dev-yapp.suitestudy.com:4641/file/image/...",
        )
        val latestImageUrl: String?,
        @field:Schema(description = "즐겨찾기 갯수", example = "1")
        val totalCount: Long,
    )
}
