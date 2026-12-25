package com.neki.api.collaboration.infra.client

import com.neki.api.map.application.GetBrandUseCase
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
class CollaborationMapClient(private val getBrandUseCase: GetBrandUseCase) : MapClient {

    override fun findOrderedBrands(userId: Long): List<CollaborationBrand> =
        getBrandUseCase.execute(MapQuery.GetBrand(userId)).map {
            CollaborationBrand(id = it.id, name = it.name, logoStorageKey = it.storageKey)
        }
}
