package com.neki.admin.map.api

import com.neki.core.domain.vo.CountedPage
import com.neki.domain.brand.models.Brand
import com.neki.domain.map.models.PhotoBoothListItem
import com.neki.domain.map.models.PhotoBoothSourceType
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min

object PhotoBoothAdminDto {

    class Request {
        /**
         * 조건은 넘기지 않으면 거르지 않는다. keyword 는 앞뒤 공백을 지우고 비면 거르지 않으며, 지점명 부분일치(대소문자 무시)다.
         */
        data class GetPhotoBooths(
            val brandId: Long? = null,
            val keyword: String? = null,
            val sourceType: PhotoBoothSourceType? = null,
            @field:Min(value = 0, message = "page는 0 이상이어야 합니다.")
            val page: Int = DEFAULT_PAGE,
            @field:Min(value = 1, message = "size는 1 이상이어야 합니다.")
            @field:Max(value = MAX_SIZE, message = "size는 {value} 이하여야 합니다.")
            val size: Int = DEFAULT_SIZE,
        )

        companion object {
            const val DEFAULT_PAGE = 0
            const val DEFAULT_SIZE = 20
            const val MAX_SIZE = 100L
        }
    }

    class Response {
        /**
         * totalCount 는 현재 페이지가 아니라 조건에 맞는 전체 수다.
         */
        data class GetPhotoBooths(val totalCount: Long, val totalPages: Int, val photoBooths: List<Item>) {
            /**
             * 살아있는 브랜드가 없으면 brandId·brandName 은 null 이고 exposedOnMap 은 false 다.
             * manualPhotoBoothId 는 관리자 등록 지점(idx manual-<id>)일 때만 있다.
             */
            data class Item(
                val platform: String,
                val idx: String,
                val brandId: Long?,
                val brandName: String?,
                val name: String,
                val address: String?,
                val longitude: Double?,
                val latitude: Double?,
                val sourceType: PhotoBoothSourceType,
                val exposedOnMap: Boolean,
                val manualPhotoBoothId: Long?,
            )

            companion object {
                /** brandByCode 는 삭제되지 않은 모든 브랜드. 부스의 platform 이 브랜드 코드다 */
                fun of(page: CountedPage<PhotoBoothListItem>, brandByCode: Map<String, Brand>): GetPhotoBooths =
                    GetPhotoBooths(
                        totalCount = page.totalCount,
                        totalPages = page.totalPages,
                        photoBooths = page.items.map {
                            val brand: Brand? = brandByCode[it.key.platform]
                            Item(
                                platform = it.key.platform,
                                idx = it.key.idx,
                                brandId = brand?.id,
                                brandName = brand?.name,
                                name = it.name,
                                address = it.address,
                                longitude = it.longitude,
                                latitude = it.latitude,
                                sourceType = it.sourceType,
                                exposedOnMap = brand?.exposeToMap == true,
                                manualPhotoBoothId = it.manualPhotoBoothId,
                            )
                        },
                    )
            }
        }
    }
}
