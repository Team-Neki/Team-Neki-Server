package com.neki.api.brand.application

import com.neki.api.brand.application.dto.BrandAssembler
import com.neki.api.brand.application.dto.BrandResult
import com.neki.core.annotation.UseCase
import com.neki.domain.brand.client.MediaClient
import com.neki.domain.brand.models.Brand
import com.neki.domain.brand.models.MediaMetadata
import com.neki.domain.brand.service.BrandService

/**
 * fileName       : GetVisibleBrandsWithLogoUseCase
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 지도에 노출 중인(exposeToMap) 브랜드와 로고 조회
 */
@UseCase
class GetVisibleBrandsWithLogoUseCase(private val brandService: BrandService, private val mediaClient: MediaClient) {

    fun execute(): List<BrandResult.GetBrandWithLogo> {
        val brands: List<Brand> = brandService.getVisibleBrands()

        val medias: List<MediaMetadata> = mediaClient.getMediaMetadata(brands.mapNotNull { it.mediaId })

        return BrandAssembler.toBrandsWithLogo(brands, medias)
    }
}
