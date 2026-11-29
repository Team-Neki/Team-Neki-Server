package com.neki.admin.map.api

import com.neki.core.domain.vo.CountedPage
import com.neki.domain.map.models.ManualPhotoBooth
import jakarta.validation.constraints.DecimalMax
import jakarta.validation.constraints.DecimalMin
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
            @field:DecimalMin(value = "-180", message = "longitude는 -180 이상이어야 합니다.")
            @field:DecimalMax(value = "180", message = "longitude는 180 이하여야 합니다.")
            val longitude: Double?,
            @field:NotNull(message = "latitude는 필수 입력값입니다.")
            @field:DecimalMin(value = "-90", message = "latitude는 -90 이상이어야 합니다.")
            @field:DecimalMax(value = "90", message = "latitude는 90 이하여야 합니다.")
            val latitude: Double?,
        )

        /**
         * 넘기지 않은 필드는 변경하지 않는다. 하나도 넘기지 않거나 경도·위도 중 하나만 넘기면 400 이다.
         */
        data class UpdateManualPhotoBooth(
            val brandId: Long? = null,
            @field:Pattern(regexp = ".*\\S.*", message = "branchName은 공백일 수 없습니다.")
            @field:Size(max = 255, message = "branchName은 255자 이하여야 합니다.")
            val branchName: String? = null,
            @field:Pattern(regexp = ".*\\S.*", message = "address는 공백일 수 없습니다.")
            @field:Size(max = 255, message = "address는 255자 이하여야 합니다.")
            val address: String? = null,
            @field:Size(max = 32, message = "phone은 32자 이하여야 합니다.")
            val phone: String? = null,
            @field:DecimalMin(value = "-180", message = "longitude는 -180 이상이어야 합니다.")
            @field:DecimalMax(value = "180", message = "longitude는 180 이하여야 합니다.")
            val longitude: Double? = null,
            @field:DecimalMin(value = "-90", message = "latitude는 -90 이상이어야 합니다.")
            @field:DecimalMax(value = "90", message = "latitude는 90 이하여야 합니다.")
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
            )

            companion object {
                fun of(page: CountedPage<ManualPhotoBooth>): GetManualPhotoBooths = GetManualPhotoBooths(
                    totalCount = page.totalCount,
                    totalPages = page.totalPages,
                    manualPhotoBooths = page.items.map {
                        Item(
                            id = it.id!!,
                            brandId = it.brandId,
                            branchName = it.branchName,
                            address = it.address,
                            phone = it.phone,
                            longitude = it.longitude,
                            latitude = it.latitude,
                            createdAt = it.createdAt!!,
                            updatedAt = it.updatedAt!!,
                        )
                    },
                )
            }
        }
    }
}
