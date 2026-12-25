package com.neki.api.map.application

import com.neki.api.map.application.dto.BrandAssembler
import com.neki.api.map.application.dto.MapResult
import com.neki.core.annotation.UseCase
import com.neki.domain.map.client.MediaClient
import com.neki.domain.map.models.Brand
import com.neki.domain.map.models.MediaMetadata
import com.neki.domain.map.service.BrandService

/**
 * fileName       : GetVisibleBrandsUseCase
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 지도에 노출 중인(exposeToMap) 브랜드 조회. 사용자별 순서가 필요하면 GetBrandUseCase 를 쓴다
 */
@UseCase
class GetVisibleBrandsUseCase(private val brandService: BrandService, private val mediaClient: MediaClient) {

    fun execute(): List<MapResult.GetBrand> {
        val brands: List<Brand> = brandService.getVisibleBrands()

        val medias: List<MediaMetadata> = mediaClient.getMediaMetadata(brands.mapNotNull { it.mediaId })

        return BrandAssembler.toBrands(brands, medias)
    }
}
