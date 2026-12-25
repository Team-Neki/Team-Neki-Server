package com.neki.api.collaboration.infra.client

import com.neki.api.brand.application.GetVisibleBrandsWithLogoUseCase
import com.neki.domain.collaboration.client.BrandClient
import com.neki.domain.collaboration.models.CollaborationBrand
import org.springframework.stereotype.Component

/**
 * fileName       : CollaborationBrandClient
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : monolithic architecture brand client
 */
@Component
class CollaborationBrandClient(private val getVisibleBrandsWithLogoUseCase: GetVisibleBrandsWithLogoUseCase) :
    BrandClient {

    override fun findBrands(): List<CollaborationBrand> = getVisibleBrandsWithLogoUseCase.execute().map {
        CollaborationBrand(id = it.id, name = it.name, logoStorageKey = it.logoStorageKey)
    }
}
