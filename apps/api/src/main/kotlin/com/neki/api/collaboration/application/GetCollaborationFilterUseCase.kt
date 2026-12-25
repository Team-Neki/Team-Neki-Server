package com.neki.api.collaboration.application

import com.neki.api.collaboration.application.dto.CollaborationResult
import com.neki.core.annotation.UseCase
import com.neki.domain.collaboration.client.MapClient
import com.neki.domain.collaboration.dto.CollaborationQuery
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
    private val mapClient: MapClient,
) {
    fun execute(query: CollaborationQuery.GetFilter): CollaborationResult.GetFilter {
        val feed: CollaborationFeed = collaborationService.getFeed(mapClient.findOrderedBrands(query.userId))

        return CollaborationResult.GetFilter(
            brandCounts = feed.brandCounts(query.filter),
            statusCounts = feed.statusCounts(query.filter),
        )
    }
}
