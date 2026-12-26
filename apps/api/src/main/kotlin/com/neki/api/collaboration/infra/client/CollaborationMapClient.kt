package com.neki.api.collaboration.infra.client

import com.neki.api.map.application.GetVisibleBrandsUseCase
import com.neki.api.map.application.OrderBrandIdsUseCase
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
    private val orderBrandIdsUseCase: OrderBrandIdsUseCase,
) : MapClient {

    override fun findBrands(): List<CollaborationBrand> = getVisibleBrandsUseCase.execute().map {
        CollaborationBrand(id = it.id, name = it.name, logoStorageKey = it.storageKey)
    }

    override fun orderBrandIds(userId: Long, brandIds: List<Long>): List<Long> =
        orderBrandIdsUseCase.execute(MapQuery.OrderBrandIds(userId, brandIds))
}
