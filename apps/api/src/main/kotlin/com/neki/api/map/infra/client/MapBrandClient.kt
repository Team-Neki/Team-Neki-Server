package com.neki.api.map.infra.client

import com.neki.api.brand.application.GetAllBrandIdsUseCase
import com.neki.api.brand.application.GetVisibleBrandsUseCase
import com.neki.api.brand.application.GetVisibleBrandsWithLogoUseCase
import com.neki.domain.map.client.BrandClient
import com.neki.domain.map.models.MapBrand
import com.neki.domain.map.models.MapBrandWithLogo
import com.neki.domain.map.models.MapBrands
import org.springframework.stereotype.Component

/**
 * fileName       : MapBrandClient
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : monolithic architecture brand client
 */
@Component
class MapBrandClient(
    private val getVisibleBrandsUseCase: GetVisibleBrandsUseCase,
    private val getVisibleBrandsWithLogoUseCase: GetVisibleBrandsWithLogoUseCase,
    private val getAllBrandIdsUseCase: GetAllBrandIdsUseCase,
) : BrandClient {

    override fun findVisibleBrands(): MapBrands =
        MapBrands(getVisibleBrandsUseCase.execute().map { MapBrand(id = it.id, name = it.name, code = it.code) })

    override fun findVisibleBrandsWithLogo(): List<MapBrandWithLogo> = getVisibleBrandsWithLogoUseCase.execute().map {
        MapBrandWithLogo(
            brand = MapBrand(id = it.id, name = it.name, code = it.code),
            logoStorageKey = it.logoStorageKey,
        )
    }

    override fun findAllBrandIds(): Set<Long> = getAllBrandIdsUseCase.execute()
}
