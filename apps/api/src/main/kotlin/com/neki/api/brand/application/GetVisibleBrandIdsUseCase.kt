package com.neki.api.brand.application

import com.neki.core.annotation.UseCase
import com.neki.domain.brand.dto.BrandQuery
import com.neki.domain.brand.service.BrandService

/**
 * fileName       : GetVisibleBrandIdsUseCase
 * description    : 지도에 노출 중인(exposeToMap) 브랜드 ID 조회
 */
@UseCase
class GetVisibleBrandIdsUseCase(private val brandService: BrandService) {

    fun execute(query: BrandQuery.GetVisibleBrandIds): List<Long> = brandService.getVisibleBrandIds(query)
}
