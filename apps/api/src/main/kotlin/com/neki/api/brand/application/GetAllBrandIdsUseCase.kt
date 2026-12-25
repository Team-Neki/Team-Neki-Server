package com.neki.api.brand.application

import com.neki.core.annotation.UseCase
import com.neki.domain.brand.service.BrandService

/**
 * fileName       : GetAllBrandIdsUseCase
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 삭제되지 않은 모든 브랜드 ID 조회. 숨김 브랜드도 들어 있다
 */
@UseCase
class GetAllBrandIdsUseCase(private val brandService: BrandService) {

    fun execute(): Set<Long> = brandService.getAllBrands().mapNotNull { it.id }.toSet()
}
