package com.neki.api.map.application

import com.neki.api.map.application.dto.MapResult
import com.neki.core.annotation.UseCase
import com.neki.domain.map.client.BrandClient
import com.neki.domain.map.dto.MapQuery
import com.neki.domain.map.models.MapBrandWithLogo
import com.neki.domain.map.service.BrandOrderService

/**
 * fileName       : GetBrandUseCase
 * author         : darren
 * date           : 2026. 1. 21. 14:41
 * description    : 지도 브랜드 필터 조회. 노출 브랜드를 사용자가 정한 순서로 놓는다
 */
@UseCase
class GetBrandUseCase(private val brandOrderService: BrandOrderService, private val brandClient: BrandClient) {

    fun execute(query: MapQuery.GetBrand): List<MapResult.GetBrand> {
        val brandById: Map<Long, MapBrandWithLogo> = brandClient.findVisibleBrandsWithLogo().associateBy { it.brand.id }

        return brandOrderService.orderBrandIds(query.userId, brandById.keys.toList()).map { brandId ->
            val (brand, logoStorageKey) = brandById.getValue(brandId)
            MapResult.GetBrand(id = brand.id, name = brand.name, code = brand.code, storageKey = logoStorageKey)
        }
    }
}
