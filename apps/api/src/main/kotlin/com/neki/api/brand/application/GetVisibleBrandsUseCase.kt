package com.neki.api.brand.application

import com.neki.api.brand.application.dto.BrandResult
import com.neki.core.annotation.UseCase
import com.neki.domain.brand.service.BrandService

/**
 * fileName       : GetVisibleBrandsUseCase
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 지도에 노출 중인(exposeToMap) 브랜드 조회. 로고가 필요하면 GetVisibleBrandsWithLogoUseCase 를 쓴다
 */
@UseCase
class GetVisibleBrandsUseCase(private val brandService: BrandService) {

    fun execute(): List<BrandResult.GetBrand> =
        brandService.getVisibleBrands().map { BrandResult.GetBrand(id = it.id!!, name = it.name, code = it.code) }
}
