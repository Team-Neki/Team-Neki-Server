package com.neki.api.collaboration.application

import com.neki.api.collaboration.application.dto.CollaborationResult
import com.neki.core.annotation.UseCase
import com.neki.domain.collaboration.client.BrandClient
import com.neki.domain.collaboration.client.MapClient
import com.neki.domain.collaboration.dto.CollaborationQuery
import com.neki.domain.collaboration.models.CollaborationBrand
import com.neki.domain.collaboration.models.CollaborationFeed
import com.neki.domain.collaboration.service.CollaborationService

/**
 * fileName       : GetCollaborationFilterUseCase
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보 목록의 브랜드·상태 칩 조회
 */
@UseCase
class GetCollaborationFilterUseCase(
    private val collaborationService: CollaborationService,
    private val brandClient: BrandClient,
    private val mapClient: MapClient,
) {
    fun execute(query: CollaborationQuery.GetFilter): CollaborationResult.GetFilter {
        val brandById: Map<Long, CollaborationBrand> = brandClient.findBrands().associateBy { it.id }
        val orderedBrands: List<CollaborationBrand> =
            mapClient.orderBrandIds(query.userId, brandById.keys.toList()).map { brandById.getValue(it) }

        val feed: CollaborationFeed = collaborationService.getFeed(orderedBrands)

        return CollaborationResult.GetFilter(
            brandCounts = feed.brandCounts(query.filter),
            statusCounts = feed.statusCounts(query.filter),
        )
    }
}
