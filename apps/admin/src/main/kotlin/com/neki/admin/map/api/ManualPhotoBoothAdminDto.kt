package com.neki.admin.map.api

import com.neki.core.domain.vo.CountedPage
import com.neki.domain.map.models.ManualPhotoBooth
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.time.LocalDateTime

object ManualPhotoBoothAdminDto {

    class Request {
        data class GetManualPhotoBooths(
            val brandId: Long? = null,
            @field:Min(value = 0, message = "page는 0 이상이어야 합니다.")
            val page: Int = DEFAULT_PAGE,
            @field:Min(value = 1, message = "size는 1 이상이어야 합니다.")
            @field:Max(value = MAX_SIZE, message = "size는 {value} 이하여야 합니다.")
            val size: Int = DEFAULT_SIZE,
        )

        /**
         * 좌표는 한국 범위(경도 124.5~132.0, 위도 33.0~38.6)만 받는다. phone 은 빈 문자열이면 저장하지 않는다.
         */
        data class AddManualPhotoBooth(
            @field:NotNull(message = "brandId는 필수 입력값입니다.")
            val brandId: Long?,
            @field:NotBlank(message = "branchName은 공백일 수 없습니다.")
            @field:Size(max = 255, message = "branchName은 255자 이하여야 합니다.")
            val branchName: String,
            @field:NotBlank(message = "address는 공백일 수 없습니다.")
            @field:Size(max = 255, message = "address는 255자 이하여야 합니다.")
            val address: String,
            @field:Size(max = 32, message = "phone은 32자 이하여야 합니다.")
            val phone: String? = null,
            @field:NotNull(message = "longitude는 필수 입력값입니다.")
            val longitude: Double?,
            @field:NotNull(message = "latitude는 필수 입력값입니다.")
            val latitude: Double?,
        )

        /**
         * 넘기지 않은 필드는 변경하지 않는다. 하나도 넘기지 않거나 경도·위도 중 하나만 넘기면 400 이다.
         * phone 은 빈 문자열("")을 보내면 지운다. 브랜드는 원천 키의 일부라 바꿀 수 없고 삭제 후 다시 등록한다.
         */
        data class UpdateManualPhotoBooth(
            @field:Pattern(regexp = ".*\\S.*", message = "branchName은 공백일 수 없습니다.")
            @field:Size(max = 255, message = "branchName은 255자 이하여야 합니다.")
            val branchName: String? = null,
            @field:Pattern(regexp = ".*\\S.*", message = "address는 공백일 수 없습니다.")
            @field:Size(max = 255, message = "address는 255자 이하여야 합니다.")
            val address: String? = null,
            @field:Size(max = 32, message = "phone은 32자 이하여야 합니다.")
            val phone: String? = null,
            val longitude: Double? = null,
            val latitude: Double? = null,
        )

        companion object {
            const val DEFAULT_PAGE = 0
            const val DEFAULT_SIZE = 10
            const val MAX_SIZE = 100L
        }
    }

    class Response {
        /**
         * totalCount 는 현재 페이지가 아니라 조건에 맞는 전체 수다.
         */
        data class GetManualPhotoBooths(val totalCount: Long, val totalPages: Int, val manualPhotoBooths: List<Item>) {
            /**
             * reflectedOnMap 은 마지막 Workflow enrich 결과(tb_photo_booth_enriched)가 이 지점의 마지막 수정 내용을 실었고,
             * 브랜드가 지도 노출이며 좌표가 있어 지금 지도에 그대로 나오는지다. 수정 뒤 다음 enrich 전이면 false 다.
             * 단건 조회(GET /admin/photo-booth/manual/{id})도 이 모양으로 내려준다.
             */
            data class Item(
                val id: Long,
                val brandId: Long,
                val branchName: String,
                val address: String,
                val phone: String?,
                val longitude: Double,
                val latitude: Double,
                val createdAt: LocalDateTime,
                val updatedAt: LocalDateTime,
                val reflectedOnMap: Boolean,
            ) {
                companion object {
                    fun of(booth: ManualPhotoBooth, reflectedOnMap: Boolean): Item = Item(
                        id = booth.id!!,
                        brandId = booth.brandId,
                        branchName = booth.branchName,
                        address = booth.address,
                        phone = booth.phone,
                        longitude = booth.longitude,
                        latitude = booth.latitude,
                        createdAt = booth.createdAt!!,
                        updatedAt = booth.updatedAt!!,
                        reflectedOnMap = reflectedOnMap,
                    )
                }
            }

            companion object {
                fun of(page: CountedPage<ManualPhotoBooth>, reflectedIds: Set<Long>): GetManualPhotoBooths =
                    GetManualPhotoBooths(
                        totalCount = page.totalCount,
                        totalPages = page.totalPages,
                        manualPhotoBooths = page.items.map { Item.of(it, it.id in reflectedIds) },
                    )
            }
        }
    }
}
