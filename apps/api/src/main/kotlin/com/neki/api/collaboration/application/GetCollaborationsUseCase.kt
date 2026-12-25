package com.neki.api.collaboration.application

import com.neki.api.collaboration.application.dto.CollaborationAssembler
import com.neki.api.collaboration.application.dto.CollaborationResult
import com.neki.core.annotation.UseCase
import com.neki.core.domain.vo.Page
import com.neki.core.transaction.TransactionRunner
import com.neki.domain.collaboration.client.MapClient
import com.neki.domain.collaboration.dto.CollaborationQuery
import com.neki.domain.collaboration.models.Collaboration
import com.neki.domain.collaboration.models.CollaborationBrand
import com.neki.domain.collaboration.models.CollaborationFeed
import com.neki.domain.collaboration.service.CollaborationService

/**
 * fileName       : GetCollaborationsUseCase
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보 목록 조회. 홈·전체보기·상세 하단이 함께 쓴다
 */
@UseCase
class GetCollaborationsUseCase(
    private val collaborationService: CollaborationService,
    private val mapClient: MapClient,
    private val transactionRunner: TransactionRunner,
) {
    fun execute(query: CollaborationQuery.GetCollaborations): CollaborationResult.GetCollaborations {
        val brands: List<CollaborationBrand> = mapClient.findOrderedBrands(query.userId)

        return transactionRunner.readOnly {
            val feed: CollaborationFeed = collaborationService.getFeed(brands)
            val page: Page<Collaboration> = feed.page(query.filter, query.pagination)

            CollaborationResult.GetCollaborations(
                items = CollaborationAssembler.toItems(
                    page.items,
                    collaborationService.getMainImages(page.items),
                    feed,
                ),
                hasNext = page.hasNext,
            )
        }
    }
}
