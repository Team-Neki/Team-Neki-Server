package com.neki.api.collaboration.application

import com.neki.api.collaboration.application.dto.CollaborationAssembler
import com.neki.api.collaboration.application.dto.CollaborationResult
import com.neki.core.annotation.UseCase
import com.neki.core.transaction.TransactionRunner
import com.neki.domain.collaboration.client.MapClient
import com.neki.domain.collaboration.dto.CollaborationQuery
import com.neki.domain.collaboration.models.Collaboration
import com.neki.domain.collaboration.models.CollaborationBrand
import com.neki.domain.collaboration.models.CollaborationFeed
import com.neki.domain.collaboration.service.CollaborationService

/**
 * fileName       : GetCollaborationBannersUseCase
 * author         : koo
 * date           : 2026. 12. 26.
 * description    : 콜라보 탭 상단 배너 조회
 */
@UseCase
class GetCollaborationBannersUseCase(
    private val collaborationService: CollaborationService,
    private val mapClient: MapClient,
    private val transactionRunner: TransactionRunner,
) {
    fun execute(query: CollaborationQuery.GetBanners): CollaborationResult.GetBanners {
        val brands: List<CollaborationBrand> = mapClient.findOrderedBrands(query.userId)

        return transactionRunner.readOnly {
            val feed: CollaborationFeed = collaborationService.getFeed(brands)
            val banners: List<Collaboration> = feed.banners()

            CollaborationResult.GetBanners(
                CollaborationAssembler.toItems(banners, collaborationService.getMainImages(banners), feed),
            )
        }
    }
}
