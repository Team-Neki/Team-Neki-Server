package com.neki.api.collaboration.application

import com.neki.api.collaboration.application.dto.CollaborationAssembler
import com.neki.api.collaboration.application.dto.CollaborationResult
import com.neki.core.annotation.UseCase
import com.neki.core.domain.vo.Page
import com.neki.domain.collaboration.client.MapClient
import com.neki.domain.collaboration.dto.CollaborationQuery
import com.neki.domain.collaboration.models.Collaboration
import com.neki.domain.collaboration.models.CollaborationBrand
import com.neki.domain.collaboration.service.CollaborationService

/**
 * fileName       : GetCollaborationsUseCase
 * author         : koo
 * date           : 2026. 12. 13. 오후 10:54
 * description    : 콜라보 목록(PLP) 조회. 브랜드 전체 조회에 나오는 브랜드의 콜라보만 내려준다
 */
@UseCase
class GetCollaborationsUseCase(
    private val collaborationService: CollaborationService,
    private val mapClient: MapClient,
) {

    fun execute(query: CollaborationQuery.GetCollaborations): CollaborationResult.GetCollaborations {
        val brands: Map<Long, CollaborationBrand> = mapClient.findBrands(query.userId).associateBy { it.id }
        val page: Page<Collaboration> = collaborationService.getCollaborations(query, brands.keys)

        return CollaborationResult.GetCollaborations(
            collaborations = page.items.map { CollaborationAssembler.toCollaboration(it, brands.getValue(it.brandId)) },
            hasNext = page.hasNext,
        )
    }
}
