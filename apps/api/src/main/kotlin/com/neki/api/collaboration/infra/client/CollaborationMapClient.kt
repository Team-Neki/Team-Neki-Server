package com.neki.api.collaboration.infra.client

import com.neki.api.map.application.GetBrandUseCase
import com.neki.api.map.application.GetVisibleBrandsUseCase
import com.neki.api.map.application.dto.MapResult
import com.neki.domain.collaboration.client.MapClient
import com.neki.domain.collaboration.models.CollaborationBrand
import com.neki.domain.map.dto.MapQuery
import org.springframework.stereotype.Component

/**
 * fileName       : CollaborationMapClient
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : monolithic architecture map client
 */
@Component
class CollaborationMapClient(
    private val getVisibleBrandsUseCase: GetVisibleBrandsUseCase,
    private val getBrandUseCase: GetBrandUseCase,
) : MapClient {

    override fun findBrands(): List<CollaborationBrand> = getVisibleBrandsUseCase.execute().map { it.toBrand() }

    override fun findOrderedBrands(userId: Long): List<CollaborationBrand> =
        getBrandUseCase.execute(MapQuery.GetBrand(userId)).map { it.toBrand() }

    private fun MapResult.GetBrand.toBrand(): CollaborationBrand =
        CollaborationBrand(id = id, name = name, logoStorageKey = storageKey)
}
